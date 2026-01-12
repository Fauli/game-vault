package ch.sbebe.boardgames.ui.inventory

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Tests for filter logic in InventoryViewModel.
 *
 * These are pure functions that determine whether a game matches
 * various filter criteria. Testing these ensures the core filtering
 * logic works correctly regardless of ViewModel/Flow complexity.
 */
class FilterTests {

    // ==================== PlayingTimeFilter Tests ====================

    @Test
    fun `PlayingTimeFilter ANY matches all games`() {
        val filter = PlayingTimeFilter.ANY

        assertThat(filter.matches(null)).isTrue()
        assertThat(filter.matches(0)).isTrue()
        assertThat(filter.matches(15)).isTrue()
        assertThat(filter.matches(60)).isTrue()
        assertThat(filter.matches(180)).isTrue()
    }

    @Test
    fun `PlayingTimeFilter QUICK matches games under 30 minutes`() {
        val filter = PlayingTimeFilter.QUICK

        assertThat(filter.matches(null)).isFalse()
        assertThat(filter.matches(0)).isTrue()
        assertThat(filter.matches(15)).isTrue()
        assertThat(filter.matches(29)).isTrue()
        assertThat(filter.matches(30)).isFalse()
        assertThat(filter.matches(60)).isFalse()
    }

    @Test
    fun `PlayingTimeFilter MEDIUM matches games 30-60 minutes`() {
        val filter = PlayingTimeFilter.MEDIUM

        assertThat(filter.matches(null)).isFalse()
        assertThat(filter.matches(29)).isFalse()
        assertThat(filter.matches(30)).isTrue()
        assertThat(filter.matches(45)).isTrue()
        assertThat(filter.matches(60)).isTrue()
        assertThat(filter.matches(61)).isFalse()
    }

    @Test
    fun `PlayingTimeFilter LONG matches games 61-120 minutes`() {
        val filter = PlayingTimeFilter.LONG

        assertThat(filter.matches(null)).isFalse()
        assertThat(filter.matches(60)).isFalse()
        assertThat(filter.matches(61)).isTrue()
        assertThat(filter.matches(90)).isTrue()
        assertThat(filter.matches(120)).isTrue()
        assertThat(filter.matches(121)).isFalse()
    }

    @Test
    fun `PlayingTimeFilter EPIC matches games over 120 minutes`() {
        val filter = PlayingTimeFilter.EPIC

        assertThat(filter.matches(null)).isFalse()
        assertThat(filter.matches(120)).isFalse()
        assertThat(filter.matches(121)).isTrue()
        assertThat(filter.matches(180)).isTrue()
        assertThat(filter.matches(360)).isTrue()
    }

    // ==================== ComplexityFilter Tests ====================

    @Test
    fun `ComplexityFilter ANY matches all games`() {
        val filter = ComplexityFilter.ANY

        assertThat(filter.matches(null)).isTrue()
        assertThat(filter.matches(0.0)).isTrue()
        assertThat(filter.matches(1.5)).isTrue()
        assertThat(filter.matches(3.0)).isTrue()
        assertThat(filter.matches(5.0)).isTrue()
    }

    @Test
    fun `ComplexityFilter LIGHT matches weight under 1_5`() {
        val filter = ComplexityFilter.LIGHT

        assertThat(filter.matches(null)).isFalse()
        assertThat(filter.matches(0.5)).isTrue()
        assertThat(filter.matches(1.0)).isTrue()
        assertThat(filter.matches(1.49)).isTrue()
        assertThat(filter.matches(1.5)).isFalse()
    }

    @Test
    fun `ComplexityFilter MEDIUM_LIGHT matches weight 1_5 to 2_49`() {
        val filter = ComplexityFilter.MEDIUM_LIGHT

        assertThat(filter.matches(null)).isFalse()
        assertThat(filter.matches(1.49)).isFalse()
        assertThat(filter.matches(1.5)).isTrue()
        assertThat(filter.matches(2.0)).isTrue()
        assertThat(filter.matches(2.49)).isTrue()
        assertThat(filter.matches(2.5)).isFalse()
    }

    @Test
    fun `ComplexityFilter MEDIUM matches weight 2_5 to 3_49`() {
        val filter = ComplexityFilter.MEDIUM

        assertThat(filter.matches(null)).isFalse()
        assertThat(filter.matches(2.49)).isFalse()
        assertThat(filter.matches(2.5)).isTrue()
        assertThat(filter.matches(3.0)).isTrue()
        assertThat(filter.matches(3.49)).isTrue()
        assertThat(filter.matches(3.5)).isFalse()
    }

    @Test
    fun `ComplexityFilter HEAVY matches weight 3_5 and above`() {
        val filter = ComplexityFilter.HEAVY

        assertThat(filter.matches(null)).isFalse()
        assertThat(filter.matches(3.49)).isFalse()
        assertThat(filter.matches(3.5)).isTrue()
        assertThat(filter.matches(4.0)).isTrue()
        assertThat(filter.matches(5.0)).isTrue()
    }

    // ==================== PlayedFilter Tests ====================

    @Test
    fun `PlayedFilter ALL matches all games`() {
        val filter = PlayedFilter.ALL

        assertThat(filter.matches(true)).isTrue()
        assertThat(filter.matches(false)).isTrue()
    }

    @Test
    fun `PlayedFilter PLAYED matches only played games`() {
        val filter = PlayedFilter.PLAYED

        assertThat(filter.matches(true)).isTrue()
        assertThat(filter.matches(false)).isFalse()
    }

    @Test
    fun `PlayedFilter UNPLAYED matches only unplayed games`() {
        val filter = PlayedFilter.UNPLAYED

        assertThat(filter.matches(true)).isFalse()
        assertThat(filter.matches(false)).isTrue()
    }

    // ==================== InventoryFilters Tests ====================

    @Test
    fun `InventoryFilters activeCount returns 0 for default filters`() {
        val filters = InventoryFilters()

        assertThat(filters.activeCount).isEqualTo(0)
    }

    @Test
    fun `InventoryFilters activeCount counts player count filter`() {
        val filters = InventoryFilters(playerCount = 4)

        assertThat(filters.activeCount).isEqualTo(1)
    }

    @Test
    fun `InventoryFilters activeCount counts playing time filter`() {
        val filters = InventoryFilters(playingTime = PlayingTimeFilter.QUICK)

        assertThat(filters.activeCount).isEqualTo(1)
    }

    @Test
    fun `InventoryFilters activeCount counts complexity filter`() {
        val filters = InventoryFilters(complexity = ComplexityFilter.HEAVY)

        assertThat(filters.activeCount).isEqualTo(1)
    }

    @Test
    fun `InventoryFilters activeCount counts played filter`() {
        val filters = InventoryFilters(played = PlayedFilter.UNPLAYED)

        assertThat(filters.activeCount).isEqualTo(1)
    }

    @Test
    fun `InventoryFilters activeCount counts tag filter`() {
        val filters = InventoryFilters(selectedTagIds = setOf("tag1", "tag2"))

        assertThat(filters.activeCount).isEqualTo(1)
    }

    @Test
    fun `InventoryFilters activeCount counts category filter`() {
        val filters = InventoryFilters(selectedCategories = setOf("Strategy"))

        assertThat(filters.activeCount).isEqualTo(1)
    }

    @Test
    fun `InventoryFilters activeCount counts mechanic filter`() {
        val filters = InventoryFilters(selectedMechanics = setOf("Deck Building"))

        assertThat(filters.activeCount).isEqualTo(1)
    }

    @Test
    fun `InventoryFilters activeCount counts showExpansions when true`() {
        val filters = InventoryFilters(showExpansions = true)

        assertThat(filters.activeCount).isEqualTo(1)
    }

    @Test
    fun `InventoryFilters activeCount accumulates multiple filters`() {
        val filters = InventoryFilters(
            playerCount = 2,
            playingTime = PlayingTimeFilter.MEDIUM,
            complexity = ComplexityFilter.LIGHT,
            played = PlayedFilter.PLAYED,
            selectedTagIds = setOf("tag1"),
            selectedCategories = setOf("Strategy"),
            selectedMechanics = setOf("Deck Building"),
            showExpansions = true
        )

        assertThat(filters.activeCount).isEqualTo(8)
    }

    // ==================== PlayerCountFilter Tests ====================

    @Test
    fun `PlayerCountFilter isActive is false when playerCount is null`() {
        val filter = PlayerCountFilter(playerCount = null)

        assertThat(filter.isActive).isFalse()
    }

    @Test
    fun `PlayerCountFilter isActive is true when playerCount is set`() {
        val filter = PlayerCountFilter(playerCount = 4)

        assertThat(filter.isActive).isTrue()
    }

    // ==================== SortOrder Tests ====================

    @Test
    fun `SortOrder has correct labels`() {
        assertThat(SortOrder.ALPHABETICAL.label).isEqualTo("A-Z")
        assertThat(SortOrder.RECENT.label).isEqualTo("Recently Added")
        assertThat(SortOrder.RECENTLY_PLAYED.label).isEqualTo("Recently Played")
        assertThat(SortOrder.BGG_RATING.label).isEqualTo("BGG Rating")
        assertThat(SortOrder.MY_RATING.label).isEqualTo("My Rating")
    }

    // ==================== Edge Cases ====================

    @Test
    fun `PlayingTimeFilter handles boundary values correctly`() {
        // Test exact boundary values
        assertThat(PlayingTimeFilter.QUICK.matches(29)).isTrue()
        assertThat(PlayingTimeFilter.QUICK.matches(30)).isFalse()

        assertThat(PlayingTimeFilter.MEDIUM.matches(30)).isTrue()
        assertThat(PlayingTimeFilter.MEDIUM.matches(60)).isTrue()
        assertThat(PlayingTimeFilter.MEDIUM.matches(61)).isFalse()

        assertThat(PlayingTimeFilter.LONG.matches(60)).isFalse()
        assertThat(PlayingTimeFilter.LONG.matches(61)).isTrue()
        assertThat(PlayingTimeFilter.LONG.matches(120)).isTrue()
        assertThat(PlayingTimeFilter.LONG.matches(121)).isFalse()

        assertThat(PlayingTimeFilter.EPIC.matches(120)).isFalse()
        assertThat(PlayingTimeFilter.EPIC.matches(121)).isTrue()
    }

    @Test
    fun `ComplexityFilter handles boundary values correctly`() {
        // Test exact boundary values
        assertThat(ComplexityFilter.LIGHT.matches(1.49)).isTrue()
        assertThat(ComplexityFilter.LIGHT.matches(1.5)).isFalse()

        assertThat(ComplexityFilter.MEDIUM_LIGHT.matches(1.5)).isTrue()
        assertThat(ComplexityFilter.MEDIUM_LIGHT.matches(2.49)).isTrue()
        assertThat(ComplexityFilter.MEDIUM_LIGHT.matches(2.5)).isFalse()

        assertThat(ComplexityFilter.MEDIUM.matches(2.5)).isTrue()
        assertThat(ComplexityFilter.MEDIUM.matches(3.49)).isTrue()
        assertThat(ComplexityFilter.MEDIUM.matches(3.5)).isFalse()

        assertThat(ComplexityFilter.HEAVY.matches(3.5)).isTrue()
    }
}
