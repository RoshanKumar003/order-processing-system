
package com.order_processing_system;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CalculatorTest {

    @Test
    void testAddition() {

        int a = 10;
        int b = 20;

        int actual = a + b;

        assertEquals(30, actual);
    }
}
