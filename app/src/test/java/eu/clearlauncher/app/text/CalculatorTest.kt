package eu.clearlauncher.app.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class CalculatorTest {
    private fun check(expected: String, input: String) {
        val value = calculate(input)
        assertNotNull(input, value)
        assertEquals(input, 0, BigDecimal(expected).compareTo(value))
    }

    @Test
    fun multiplicationBeforeAdditionUnlessInBrackets() {
        check("14", "2+3*4")
        check("20", "(2+3)*4")
        check("5", "10-3-2")
    }

    @Test
    fun everySignForTimesAndDividedBy() {
        listOf("2 × 3", "2x3", "2X3", "2*3").forEach { check("6", it) }
        listOf("8/2", "8:2", "8÷2").forEach { check("4", it) }
    }

    @Test
    fun commaAndPointAreBothDecimal() {
        check("0.3", "0.1+0.2")
        check("2.5", "1,5+1")
        check("2.5", "1.5+1")
    }

    @Test
    fun percentLikeOnAPocketCalculator() {
        check("0.5", "50%")
        check("220", "200+10%")
        check("180", "200-10%")
        check("20", "200*10%")
    }

    @Test
    fun minusInFrontOfANumber() {
        check("-3", "-5+2")
        check("-6", "3*-2")
    }

    @Test
    fun largeWholeNumbersStayExact() = check("12345678901234567891", "12345678901234567890+1")

    @Test
    fun plainNumbersNamesAndUnfinishedInputAreNoCalculation() {
        listOf("2048", "-5", "1Password", "7-Zip", "Maps", "", " ", "2+", "(2+3", "2+3)", "1.234,5+1", "%", "x", "-", ".+1", "2 3+1")
            .forEach { assertNull(it, calculate(it)) }
    }

    @Test
    fun divisionByZeroHasNoResult() = assertNull(calculate("5/0"))

    @Test
    fun endlessInputIsIgnored() = assertNull(calculate("(".repeat(50_000) + "1+1" + ")".repeat(50_000)))

    @Test
    fun resultInTheFormatOfTheLanguage() {
        assertEquals("1.234,5", formatResult(BigDecimal("1234.50"), Locale.GERMANY))
        assertEquals("1,234.5", formatResult(BigDecimal("1234.5"), Locale.US))
        assertEquals("0,3333333333", formatResult(calculate("1/3")!!, Locale.GERMANY))
        assertEquals("1", formatResult(calculate("1/3*3")!!, Locale.GERMANY))
        assertEquals("0", formatResult(BigDecimal("-0.000000000001"), Locale.GERMANY))
    }

    @Test
    fun copiedWithoutThousandsSeparator() = assertEquals("1234,5", copyText(BigDecimal("1234.5"), Locale.GERMANY))
}
