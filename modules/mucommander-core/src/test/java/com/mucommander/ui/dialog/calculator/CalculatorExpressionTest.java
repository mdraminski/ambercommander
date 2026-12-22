/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Based on the trolCommander calculator feature by Oleg Trifonov and contributors.
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.mucommander.ui.dialog.calculator;

import com.mucommander.ui.dialog.calculator.CalculatorExpression.CalculationException;
import com.mucommander.ui.dialog.calculator.CalculatorExpression.Error;
import com.mucommander.ui.dialog.calculator.CalculatorExpression.Mode;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.expectThrows;

public class CalculatorExpressionTest {
    @Test
    public void parsesEachInputBaseAndConvertsTheResult() throws CalculationException {
        var decimal = CalculatorExpression.evaluate("(0x10 + 0b11) * 2", Mode.DEC);
        assertEquals(Mode.DEC.format(decimal), "38");
        assertEquals(Mode.HEX.format(decimal), "26");
        assertEquals(Mode.BIN.format(decimal), "100110");
        assertEquals(result("FF + 1", Mode.HEX), "100");
        assertEquals(result("0B + 1", Mode.HEX), "C");
        assertEquals(result("1010 + 1", Mode.BIN), "1011");
        assertEquals(result("0xFF & 0b1001", Mode.BIN), "1001");
    }

    @Test
    public void preservesIntegerPrecisionAndStandardOperatorPrecedence() throws CalculationException {
        assertEquals(result("FFFFFFFFFFFFFFFF + 1", Mode.HEX), "10000000000000000");
        assertEquals(result("1 + 2 << 3 & 25 ^ 4 | 1", Mode.DEC), "29");
        assertEquals(result("0xFF ^^ 0xF0", Mode.DEC), "15");
        assertEquals(result("~(1 << 64)", Mode.DEC), "-18446744073709551617");
        assertEquals(result("-8 >> 2", Mode.DEC), "-2");
        assertEquals(result("8 - 3 - 2", Mode.DEC), "3");
    }

    @Test
    public void distinguishesDecimalDivisionFromIntegerDivision() throws CalculationException {
        var fraction = CalculatorExpression.evaluate("5 / 2", Mode.DEC);
        assertEquals(Mode.DEC.format(fraction), "2.5");
        assertEquals(Mode.HEX.format(fraction), "");
        assertEquals(Mode.BIN.format(fraction), "");
        assertEquals(result("1 / 3", Mode.DEC), "0.3333333333333333333333333333333333");
        assertEquals(result("-5 / 2", Mode.HEX), "-2");
        assertEquals(result("101 % 10", Mode.BIN), "1");
    }

    @Test
    public void reportsInvalidExpressionsAndBounds() {
        assertError("10 / 0", Mode.DEC, Error.DIVISION_BY_ZERO);
        assertError("1 % 0", Mode.BIN, Error.DIVISION_BY_ZERO);
        assertError("102", Mode.BIN, Error.SYNTAX);
        assertError("(1 + 2", Mode.DEC, Error.SYNTAX);
        assertError("1 < 3", Mode.DEC, Error.SYNTAX);
        assertError("1 +", Mode.DEC, Error.SYNTAX);
        assertError("0.5 & 1", Mode.DEC, Error.INTEGER_REQUIRED);
        assertError("1 << -1", Mode.DEC, Error.OUT_OF_RANGE);
        assertError("1 << 4097", Mode.DEC, Error.OUT_OF_RANGE);
        assertError("(".repeat(130) + "1" + ")".repeat(130), Mode.DEC, Error.OUT_OF_RANGE);
    }

    private static String result(String expression, Mode mode) throws CalculationException {
        return mode.format(CalculatorExpression.evaluate(expression, mode));
    }

    private static void assertError(String expression, Mode mode, Error error) {
        assertEquals(expectThrows(CalculationException.class,
                () -> CalculatorExpression.evaluate(expression, mode)).error(), error);
    }
}
