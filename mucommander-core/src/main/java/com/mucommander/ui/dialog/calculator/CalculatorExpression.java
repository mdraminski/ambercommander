/*
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * muCommander is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.mucommander.ui.dialog.calculator;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.Locale;
import java.util.regex.Pattern;

/** Evaluates calculator expressions using exact integers and decimal arithmetic. */
final class CalculatorExpression {
    private static final int MAX_INPUT_LENGTH = 4096;
    private static final int MAX_RECURSION = 128;
    private static final int MAX_SHIFT = 4096;
    private static final int MAX_RESULT_DIGITS = 8192;
    private static final Pattern DECIMAL = Pattern.compile("[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+");

    enum Mode {
        DEC(10), HEX(16), BIN(2);

        private final int radix;

        Mode(int radix) {
            this.radix = radix;
        }

        String format(BigDecimal value) {
            BigDecimal normalized = value.stripTrailingZeros();
            if (this == DEC) {
                return normalized.toPlainString();
            }
            return normalized.scale() > 0 ? "" : normalized.toBigIntegerExact().toString(radix).toUpperCase(Locale.ROOT);
        }
    }

    enum Error {
        SYNTAX, DIVISION_BY_ZERO, INTEGER_REQUIRED, OUT_OF_RANGE
    }

    static final class CalculationException extends Exception {
        private final Error error;

        private CalculationException(Error error) {
            super(error.name());
            this.error = error;
        }

        Error error() {
            return error;
        }
    }

    // Higher precedence binds more tightly. All binary operators associate left to right.
    private enum Operator {
        SHIFT_LEFT("<<", 4), SHIFT_RIGHT(">>", 4), XOR_ALIAS("^^", 2),
        OR("|", 1), XOR("^", 2), AND("&", 3), ADD("+", 5), SUBTRACT("-", 5),
        MULTIPLY("*", 6), DIVIDE("/", 6), REMAINDER("%", 6);

        private final String token;
        private final int precedence;

        Operator(String token, int precedence) {
            this.token = token;
            this.precedence = precedence;
        }
    }

    private static final Operator[] OPERATORS = Operator.values();
    private final String input;
    private final Mode mode;
    private int index;

    private CalculatorExpression(String input, Mode mode) {
        this.input = input;
        this.mode = mode;
    }

    static BigDecimal evaluate(String input, Mode mode) throws CalculationException {
        if (input.length() > MAX_INPUT_LENGTH) {
            throw new CalculationException(Error.OUT_OF_RANGE);
        }
        var parser = new CalculatorExpression(input, mode);
        BigDecimal value = parser.expression(1, 0);
        parser.skipWhitespace();
        if (parser.index != input.length()) {
            throw new CalculationException(Error.SYNTAX);
        }
        return value;
    }

    private BigDecimal expression(int precedence, int depth) throws CalculationException {
        BigDecimal value = unary(depth);
        while (true) {
            Operator operator = nextOperator();
            if (operator == null || operator.precedence < precedence) {
                return value;
            }
            index += operator.token.length();
            value = apply(operator, value, expression(operator.precedence + 1, depth + 1));
            if (value.precision() > MAX_RESULT_DIGITS || Math.abs(value.scale()) > MAX_RESULT_DIGITS) {
                throw new CalculationException(Error.OUT_OF_RANGE);
            }
        }
    }

    private BigDecimal unary(int depth) throws CalculationException {
        if (depth >= MAX_RECURSION) {
            throw new CalculationException(Error.OUT_OF_RANGE);
        }
        skipWhitespace();
        if (take('+')) {
            return unary(depth + 1);
        }
        if (take('-')) {
            return unary(depth + 1).negate();
        }
        if (take('~')) {
            return new BigDecimal(integer(unary(depth + 1)).not());
        }
        if (take('(')) {
            BigDecimal value = expression(1, depth + 1);
            skipWhitespace();
            if (!take(')')) {
                throw new CalculationException(Error.SYNTAX);
            }
            return value;
        }
        return number();
    }

    private boolean take(char ch) {
        if (index == input.length() || input.charAt(index) != ch) {
            return false;
        }
        index++;
        return true;
    }

    private BigDecimal number() throws CalculationException {
        int start = index;
        while (index < input.length() && (Character.isLetterOrDigit(input.charAt(index)) || input.charAt(index) == '.')) {
            index++;
        }
        String token = input.substring(start, index);
        int radix = mode.radix;
        if (token.regionMatches(true, 0, "0x", 0, 2)) {
            radix = 16;
            token = token.substring(2);
        } else if (mode != Mode.HEX && token.regionMatches(true, 0, "0b", 0, 2)) {
            // In HEX, 0B is itself a valid digit sequence.
            radix = 2;
            token = token.substring(2);
        }
        try {
            if (radix != 10) {
                return new BigDecimal(new BigInteger(token, radix));
            }
            if (DECIMAL.matcher(token).matches()) {
                return new BigDecimal(token);
            }
        } catch (NumberFormatException ignored) {
            // A malformed number is reported in the same way as other invalid expressions.
        }
        throw new CalculationException(Error.SYNTAX);
    }

    private Operator nextOperator() {
        skipWhitespace();
        for (Operator operator : OPERATORS) {
            if (input.startsWith(operator.token, index)) {
                return operator;
            }
        }
        return null;
    }

    private void skipWhitespace() {
        while (index < input.length() && Character.isWhitespace(input.charAt(index))) {
            index++;
        }
    }

    private BigDecimal apply(Operator operator, BigDecimal left, BigDecimal right) throws CalculationException {
        switch (operator) {
            case ADD: return left.add(right);
            case SUBTRACT: return left.subtract(right);
            case MULTIPLY: return left.multiply(right);
            case DIVIDE:
                requireNonzero(right);
                if (mode != Mode.DEC) {
                    return left.divideToIntegralValue(right);
                }
                try {
                    return left.divide(right);
                } catch (ArithmeticException nonTerminating) {
                    return left.divide(right, MathContext.DECIMAL128);
                }
            case REMAINDER:
                requireNonzero(right);
                return left.remainder(right);
            case SHIFT_LEFT: return new BigDecimal(integer(left).shiftLeft(shift(right)));
            case SHIFT_RIGHT: return new BigDecimal(integer(left).shiftRight(shift(right)));
            case AND: return new BigDecimal(integer(left).and(integer(right)));
            case OR: return new BigDecimal(integer(left).or(integer(right)));
            case XOR:
            case XOR_ALIAS: return new BigDecimal(integer(left).xor(integer(right)));
            default: throw new AssertionError(operator);
        }
    }

    private static void requireNonzero(BigDecimal value) throws CalculationException {
        if (value.signum() == 0) {
            throw new CalculationException(Error.DIVISION_BY_ZERO);
        }
    }

    private static BigInteger integer(BigDecimal value) throws CalculationException {
        try {
            return value.toBigIntegerExact();
        } catch (ArithmeticException e) {
            throw new CalculationException(Error.INTEGER_REQUIRED);
        }
    }

    private static int shift(BigDecimal value) throws CalculationException {
        BigInteger amount = integer(value);
        if (amount.signum() < 0 || amount.compareTo(BigInteger.valueOf(MAX_SHIFT)) > 0) {
            throw new CalculationException(Error.OUT_OF_RANGE);
        }
        return amount.intValue();
    }
}
