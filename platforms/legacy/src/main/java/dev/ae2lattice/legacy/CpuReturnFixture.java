package dev.ae2lattice.legacy;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import appeng.api.config.Actionable;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.IActionHost;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.crafting.CraftingLink;
import appeng.crafting.CraftingLinkNexus;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.helpers.BaseActionSource;
import appeng.me.helpers.MachineSource;
import com.google.common.collect.ImmutableSet;
import dev.ae2lattice.server.LegacyCpuAccess;
import dev.ae2lattice.server.LegacyCpuAccounting;
import dev.ae2lattice.server.LegacyDeliveryCapture;
import dev.ae2lattice.server.LegacyDeliveryEndpoint;
import dev.ae2lattice.server.LegacyJobSnapshot;
import dev.ae2lattice.server.LegacyMachineReading;
import dev.ae2lattice.server.LegacySnapshotBatch;
import dev.ae2lattice.server.LegacySnapshotCodec;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/** Test only. Creates unplaced CPUs and calls AE2's real return method and crafting links. */
final class CpuReturnFixture {
    interface LinkFactory {
        CraftingLink create(CraftingCPUCluster cpu, ICraftingRequester requester, String jobId);
    }

    static void run(CraftingCPUCluster first, CraftingCPUCluster second, IActionHost core, IAEItemStack item,
            IAEItemStack byproduct, LinkFactory links) {
        try {
            Requester partial = new Requester(4);
            Requester remainder = new Requester(20);
            prepare(first, core, item, byproduct, links.create(first, partial, "first"));
            prepare(second, core, item, byproduct, links.create(second, remainder, "second"));
            LegacyCpuAccounting firstLedger = ledger(first);
            LegacyCpuAccounting secondLedger = ledger(second);
            BaseActionSource source = new BaseActionSource();

            IAEItemStack simulated = first.injectItems(item.copy().setStackSize(14), Actionable.SIMULATE, source);
            require(size(simulated) == 10 && firstLedger.received(item) == 0 && partial.received == 0,
                    "simulation changed accounting or consumed an item");

            partial.duringAcceptance = () -> {
                IAEItemStack surplus = first.injectItems(byproduct.copy().setStackSize(5), Actionable.MODULATE, source);
                require(size(surplus) == 2 && firstLedger.received(byproduct) == 3
                        && secondLedger.received(byproduct) == 0,
                        "nested intermediate receipt should stay on its own invocation");
            };
            IAEItemStack left = first.injectItems(item.copy().setStackSize(14), Actionable.MODULATE, source);
            require(size(left) == 10 && firstLedger.received(item) == 4, "first CPU must record partial acceptance");
            require(second.injectItems(left, Actionable.MODULATE, source) == null,
                    "remaining items should be accepted by the second requester");
            require(secondLedger.received(item) == 10 && partial.received + remainder.received == 14,
                    "the second CPU must record only its acceptance");

            IAEItemStack repeated = first.injectItems(item.copy().setStackSize(6), Actionable.MODULATE, source);
            require(size(repeated) == 6 && firstLedger.received(item) == 4,
                    "repeated return for retired work must be ignored");

            verifySnapshot(item);
            System.out.println("Lattice legacy CPU return and snapshot scenarios passed");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot initialize the legacy CPU test fixture", error);
        }
    }

    private static void verifySnapshot(IAEItemStack item) {
        ICraftingPatternDetails pattern = (ICraftingPatternDetails) Proxy.newProxyInstance(
                ICraftingPatternDetails.class.getClassLoader(), new Class<?>[]{ICraftingPatternDetails.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getPattern": return item.createItemStack();
                        case "getInputs":
                        case "getOutputs": return Collections.singletonList(item);
                        case "getCondensedInputs":
                        case "getCondensedOutputs": return new IAEItemStack[]{item};
                        case "hashCode": return System.identityHashCode(proxy);
                        case "equals": return proxy == args[0];
                        default: throw new UnsupportedOperationException(method.toString());
                    }
                });
        LegacyCpuAccounting accounting = new LegacyCpuAccounting();
        Object interfaceA = new Object();
        Object interfaceB = new Object();
        LegacyDeliveryEndpoint endpoint = new LegacyDeliveryEndpoint("fixture", 1, 2, 3);
        try (LegacyDeliveryCapture outer = new LegacyDeliveryCapture(interfaceA)) {
            try (LegacyDeliveryCapture inner = new LegacyDeliveryCapture(interfaceB)) {
                LegacyDeliveryCapture.accepted(interfaceA, endpoint);
                require(inner.endpoint() == null, "another medium must not receive the delivery");
            }
            LegacyDeliveryCapture.accepted(interfaceA, endpoint);
            require(endpoint.equals(outer.endpoint()), "nested routing did not restore the outer capture");
            accounting.recordDelivery(pattern, outer.endpoint());
        }
        LegacyDeliveryEndpoint otherEndpoint = new LegacyDeliveryEndpoint("fixture", 4, 5, 6);
        accounting.recordDelivery(pattern, otherEndpoint);
        accounting.recordDelivery(pattern, endpoint);
        accounting.expect(pattern, item.copy().setStackSize(3));
        LegacyCpuAccounting.Return receipt = accounting.beginReturn(item);
        receipt.retire(2);
        receipt.accept(2, item.copy().setStackSize(1));
        receipt.settle();
        LegacyJobSnapshot detached = accounting.snapshot(Collections.singletonMap(pattern, 2L), 42, item);
        AtomicInteger reads = new AtomicInteger();
        LegacySnapshotBatch batch = new LegacySnapshotBatch(pos -> {
            reads.incrementAndGet();
            return new LegacyMachineReading(pos, true, true, 10, 40);
        });
        LegacyCpuAccess watched = snapshotSource(detached);
        LegacyJobSnapshot snapshot = batch.read(watched);
        require(snapshot == batch.read(watched), "repeated subscription took a second CPU snapshot");
        batch.read(snapshotSource(detached));
        require(reads.get() == 2, "subscriptions did not share endpoint reads");
        ByteBuf buffer = Unpooled.buffer();
        try {
            LegacySnapshotCodec.write(buffer, snapshot);
            LegacyJobSnapshot decoded = LegacySnapshotCodec.read(buffer);
            require(decoded != null && decoded.jobId == snapshot.jobId && decoded.elapsedNanos == 42
                    && item.equals(decoded.finalOutput()) && decoded.steps.size() == 1, "snapshot failed to round trip");
            LegacyJobSnapshot.Step step = decoded.steps.get(0);
            LegacyJobSnapshot.Output output = step.outputs.get(0);
            require(step.deliveries.size() == 2 && endpoint.equals(step.deliveries.get(0).endpoint)
                    && otherEndpoint.equals(step.deliveries.get(1).endpoint), "dispatch history changed or duplicated destinations");
            LegacyMachineReading machine = step.deliveries.get(0).reading;
            require(machine != null && endpoint.equals(machine.machine) && machine.active
                    && machine.progress == 10 && machine.maxProgress == 40, "snapshot changed machine state");
            require(step.remainingRuns == 2 && step.inputs().size() == 1
                    && output.outstanding == 1 && output.received == 1
                    && item.equals(output.key()) && !buffer.isReadable(), "snapshot changed output accounting");
        } finally {
            buffer.release();
        }
    }

    private static LegacyCpuAccess snapshotSource(LegacyJobSnapshot snapshot) {
        return new LegacyCpuAccess() {
            @Override
            public void ae2lattice$recordDelivery(ICraftingPatternDetails pattern, LegacyDeliveryEndpoint endpoint) {
                throw new UnsupportedOperationException();
            }

            @Override
            public LegacyJobSnapshot ae2lattice$snapshot() {
                return snapshot;
            }
        };
    }

    @SuppressWarnings("unchecked")
    private static void prepare(CraftingCPUCluster cpu, IActionHost core, IAEItemStack output, IAEItemStack byproduct,
            CraftingLink link) throws ReflectiveOperationException {
        field("isComplete").setBoolean(cpu, false);
        field("machineSrc").set(cpu, new MachineSource(core));
        field("finalOutput").set(cpu, output.copy().setStackSize(20));
        field("myLastLink").set(cpu, link);
        IItemList<IAEItemStack> waiting = (IItemList<IAEItemStack>) field("waitingFor").get(cpu);
        waiting.add(output.copy().setStackSize(10));
        waiting.add(byproduct.copy().setStackSize(3));
    }

    private static Field field(String name) throws ReflectiveOperationException {
        Field field = CraftingCPUCluster.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static LegacyCpuAccounting ledger(CraftingCPUCluster cpu) throws ReflectiveOperationException {
        require(((LegacyCpuAccess) (Object) cpu).ae2lattice$snapshot() != null, "CPU must expose the active snapshot");
        return (LegacyCpuAccounting) field("ae2lattice$ledger").get(cpu);
    }

    static CraftingLink attach(CraftingLink cpu, CraftingLink requester, String id) {
        CraftingLinkNexus nexus = new CraftingLinkNexus(id);
        cpu.setNexus(nexus);
        requester.setNexus(nexus);
        return cpu;
    }

    private static long size(IAEItemStack stack) {
        return stack == null ? 0 : stack.getStackSize();
    }

    private static void require(boolean test, String message) {
        if (!test) throw new IllegalStateException(message);
    }

    private static final class Requester implements ICraftingRequester {
        private final long capacity;
        private long received;
        private Runnable duringAcceptance = () -> {};

        Requester(long capacity) {
            this.capacity = capacity;
        }

        @Override public IGridNode getActionableNode() { return null; }
        @Override public ImmutableSet<ICraftingLink> getRequestedJobs() { return ImmutableSet.of(); }
        @Override public void jobStateChange(ICraftingLink link) {}

        @Override
        public IAEItemStack injectCraftedItems(ICraftingLink link, IAEItemStack offered, Actionable mode) {
            long accepted = Math.min(offered.getStackSize(), capacity - received);
            if (mode == Actionable.MODULATE) {
                received += accepted;
                duringAcceptance.run();
            }
            long left = offered.getStackSize() - accepted;
            return left == 0 ? null : offered.setStackSize(left);
        }
    }
}
