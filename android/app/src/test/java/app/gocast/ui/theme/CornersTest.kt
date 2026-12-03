package app.gocast.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.Assert.assertEquals

class CornersTest {

    private fun radius(outer: Int, padding: Int, border: Int = 0, own: Int? = null): Float {
        val result = if (own == null) {
            concentricRadius(outer.dp, padding.dp, border.dp)
        } else {
            concentricRadius(outer.dp, padding.dp, border.dp, own.dp)
        }
        return result.value
    }

    @Test
    fun subtractsPadding() = assertEquals(8f, radius(12, 4), 0.001f)

    @Test
    fun borderCountsTowardTheGap() = assertEquals(7f, radius(12, 4, border = 1), 0.001f)

    @Test
    fun neverBelowHalfTheOuter() = assertEquals(6f, radius(12, 10), 0.001f)

    @Test
    fun reachesOwnRadiusAtTwiceTheOuter() = assertEquals(20f, radius(12, 24, own = 20), 0.001f)

    @Test
    fun easesTowardOwnRadiusPastTheFloor() = assertEquals(14.857f, radius(28, 20, own = 20), 0.001f)

    @Test
    fun noGapKeepsTheOuter() = assertEquals(12f, radius(12, 0), 0.001f)
}
