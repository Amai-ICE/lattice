package dev.ae2lattice.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import appeng.api.storage.data.IAEItemStack;
import org.junit.jupiter.api.Test;

class LegacyCpuAccountingTest {
    @Test
    void differentCpusAccountForTheirOwnAcceptedPortions() {
        LegacyCpuAccounting first = new LegacyCpuAccounting();
        LegacyCpuAccounting second = new LegacyCpuAccounting();

        LegacyCpuAccounting.Return firstReturn = first.beginReturn(stack(10));
        firstReturn.retire(10);
        firstReturn.accept(10, stack(6));
        firstReturn.settle();

        LegacyCpuAccounting.Return secondReturn = second.beginReturn(stack(6));
        secondReturn.retire(6);
        secondReturn.accept(6, null);
        secondReturn.settle();

        assertEquals(4, first.received(stack(1)));
        assertEquals(6, second.received(stack(1)));
    }

    @Test
    void rejectedAndRepeatedReceiptsDoNotCreditRetiredWork() {
        LegacyCpuAccounting cpu = new LegacyCpuAccounting();
        cpu.restoreOutstanding(stack(10));

        LegacyCpuAccounting.Return outer = cpu.beginReturn(stack(6));
        outer.retire(6);
        LegacyCpuAccounting.Return inner = cpu.beginReturn(stack(4));
        inner.retire(4);
        inner.accept(4, stack(4));
        inner.settle();
        outer.accept(6, stack(2));
        outer.settle();
        outer.settle();

        assertEquals(4, cpu.received(stack(1)));
    }

    private static IAEItemStack stack(long amount) {
        return (IAEItemStack) Proxy.newProxyInstance(IAEItemStack.class.getClassLoader(),
                new Class<?>[]{IAEItemStack.class}, new TestStack(amount));
    }

    private static final class TestStack implements InvocationHandler {
        private long amount;

        private TestStack(long amount) {
            this.amount = amount;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "copy": return stack(amount);
                case "getStackSize": return amount;
                case "setStackSize":
                    amount = (Long) args[0];
                    return proxy;
                case "hashCode": return 1;
                case "equals": return args[0] instanceof IAEItemStack;
                default: throw new UnsupportedOperationException(method.toString());
            }
        }
    }
}
