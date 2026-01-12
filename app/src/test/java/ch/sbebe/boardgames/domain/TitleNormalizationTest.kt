package ch.sbebe.boardgames.domain

import ch.sbebe.boardgames.bgg.BggRepository
import ch.sbebe.boardgames.domain.model.Game
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Tests for title normalization functions used in game matching and deduplication.
 *
 * Two normalization functions exist:
 * - Game.normalizeTitle(): Removes punctuation completely (no space replacement)
 * - BggRepository.normalizeTitle(): Replaces punctuation with spaces
 *
 * These tests document the behavior of both and ensure consistency.
 */
class TitleNormalizationTest {

    // ==================== Game.normalizeTitle Tests ====================

    @Test
    fun `Game normalizeTitle converts to lowercase`() {
        assertThat(Game.normalizeTitle("Catan")).isEqualTo("catan")
        assertThat(Game.normalizeTitle("CATAN")).isEqualTo("catan")
        assertThat(Game.normalizeTitle("CaTaN")).isEqualTo("catan")
    }

    @Test
    fun `Game normalizeTitle handles multi-word titles`() {
        assertThat(Game.normalizeTitle("Ticket to Ride"))
            .isEqualTo("ticket to ride")
        assertThat(Game.normalizeTitle("THE SETTLERS OF CATAN"))
            .isEqualTo("the settlers of catan")
    }

    @Test
    fun `Game normalizeTitle removes punctuation`() {
        assertThat(Game.normalizeTitle("Ticket to Ride: Europe"))
            .isEqualTo("ticket to ride europe")
        assertThat(Game.normalizeTitle("7 Wonders (2nd Edition)"))
            .isEqualTo("7 wonders 2nd edition")
        assertThat(Game.normalizeTitle("It's a Wonderful World"))
            .isEqualTo("its a wonderful world")
    }

    @Test
    fun `Game normalizeTitle handles colons and dashes`() {
        assertThat(Game.normalizeTitle("Pandemic: Legacy"))
            .isEqualTo("pandemic legacy")
        assertThat(Game.normalizeTitle("Ticket-to-Ride"))
            .isEqualTo("tickettoride")
    }

    @Test
    fun `Game normalizeTitle collapses whitespace`() {
        assertThat(Game.normalizeTitle("  Catan   ")).isEqualTo("catan")
        assertThat(Game.normalizeTitle("Ticket  to   Ride"))
            .isEqualTo("ticket to ride")
    }

    @Test
    fun `Game normalizeTitle preserves numbers`() {
        assertThat(Game.normalizeTitle("7 Wonders")).isEqualTo("7 wonders")
        assertThat(Game.normalizeTitle("1830")).isEqualTo("1830")
        assertThat(Game.normalizeTitle("Agricola 2nd Edition"))
            .isEqualTo("agricola 2nd edition")
    }

    @Test
    fun `Game normalizeTitle handles empty and blank strings`() {
        assertThat(Game.normalizeTitle("")).isEqualTo("")
        assertThat(Game.normalizeTitle("   ")).isEqualTo("")
    }

    @Test
    fun `Game normalizeTitle handles only punctuation`() {
        assertThat(Game.normalizeTitle("!!!")).isEqualTo("")
        assertThat(Game.normalizeTitle("...")).isEqualTo("")
        assertThat(Game.normalizeTitle("@#$%")).isEqualTo("")
    }

    @Test
    fun `Game normalizeTitle handles real board game titles`() {
        assertThat(Game.normalizeTitle("Wingspan: European Expansion"))
            .isEqualTo("wingspan european expansion")
        assertThat(Game.normalizeTitle("Star Wars: X-Wing (2nd Ed.)"))
            .isEqualTo("star wars xwing 2nd ed")
        assertThat(Game.normalizeTitle("Gloomhaven: Jaws of the Lion"))
            .isEqualTo("gloomhaven jaws of the lion")
        assertThat(Game.normalizeTitle("Terraforming Mars: Ares Expedition"))
            .isEqualTo("terraforming mars ares expedition")
    }

    @Test
    fun `Game normalizeTitle handles special characters in names`() {
        // Note: Non-ASCII characters like accented letters are removed
        assertThat(Game.normalizeTitle("Tzolk'in")).isEqualTo("tzolkin")
        assertThat(Game.normalizeTitle("Tzolk'in: The Mayan Calendar"))
            .isEqualTo("tzolkin the mayan calendar")
    }

    // ==================== BggRepository.normalizeTitle Tests ====================

    @Test
    fun `BggRepository normalizeTitle converts to lowercase`() {
        assertThat(BggRepository.normalizeTitle("Catan")).isEqualTo("catan")
        assertThat(BggRepository.normalizeTitle("CATAN")).isEqualTo("catan")
    }

    @Test
    fun `BggRepository normalizeTitle replaces punctuation with spaces`() {
        // Key difference: BggRepository replaces punctuation with space
        assertThat(BggRepository.normalizeTitle("Ticket to Ride: Europe"))
            .isEqualTo("ticket to ride europe")
        assertThat(BggRepository.normalizeTitle("Ticket-to-Ride"))
            .isEqualTo("ticket to ride")
    }

    @Test
    fun `BggRepository normalizeTitle handles parentheses`() {
        assertThat(BggRepository.normalizeTitle("7 Wonders (2nd Edition)"))
            .isEqualTo("7 wonders 2nd edition")
    }

    @Test
    fun `BggRepository normalizeTitle collapses whitespace`() {
        assertThat(BggRepository.normalizeTitle("  Catan   ")).isEqualTo("catan")
        assertThat(BggRepository.normalizeTitle("Ticket  to   Ride"))
            .isEqualTo("ticket to ride")
    }

    @Test
    fun `BggRepository normalizeTitle handles empty and blank strings`() {
        assertThat(BggRepository.normalizeTitle("")).isEqualTo("")
        assertThat(BggRepository.normalizeTitle("   ")).isEqualTo("")
    }

    @Test
    fun `BggRepository normalizeTitle handles only punctuation`() {
        assertThat(BggRepository.normalizeTitle("!!!")).isEqualTo("")
        assertThat(BggRepository.normalizeTitle("@#$")).isEqualTo("")
    }

    // ==================== Normalization Consistency Tests ====================

    @Test
    fun `both normalizers produce same result for simple titles`() {
        val titles = listOf("Catan", "Wingspan", "Pandemic", "7 Wonders")

        titles.forEach { title ->
            assertThat(Game.normalizeTitle(title))
                .isEqualTo(BggRepository.normalizeTitle(title))
        }
    }

    @Test
    fun `both normalizers produce same result for titles with colons`() {
        // Both should produce same result for colon-separated titles
        assertThat(Game.normalizeTitle("Pandemic: Legacy"))
            .isEqualTo(BggRepository.normalizeTitle("Pandemic: Legacy"))
    }

    @Test
    fun `normalizers differ on hyphenated words`() {
        // Game removes hyphens without space: "tickettoride"
        // BggRepository replaces hyphens with space: "ticket to ride"
        val gameResult = Game.normalizeTitle("Ticket-to-Ride")
        val bggResult = BggRepository.normalizeTitle("Ticket-to-Ride")

        assertThat(gameResult).isEqualTo("tickettoride")
        assertThat(bggResult).isEqualTo("ticket to ride")
    }

    // ==================== Edge Cases ====================

    @Test
    fun `normalizeTitle handles tabs and newlines`() {
        assertThat(Game.normalizeTitle("Ticket\tto\nRide"))
            .isEqualTo("ticket to ride")
        assertThat(BggRepository.normalizeTitle("Ticket\tto\nRide"))
            .isEqualTo("ticket to ride")
    }

    @Test
    fun `normalizeTitle handles mixed case with numbers`() {
        assertThat(Game.normalizeTitle("7th Continent"))
            .isEqualTo("7th continent")
        assertThat(Game.normalizeTitle("1830: Railways & Robber Barons"))
            .isEqualTo("1830 railways robber barons")
    }

    @Test
    fun `normalizeTitle handles apostrophes`() {
        assertThat(Game.normalizeTitle("It's a Wonderful World"))
            .isEqualTo("its a wonderful world")
        assertThat(Game.normalizeTitle("King's Dilemma"))
            .isEqualTo("kings dilemma")
    }

    @Test
    fun `normalizeTitle handles quotes`() {
        assertThat(Game.normalizeTitle("\"Quacks\" of Quedlinburg"))
            .isEqualTo("quacks of quedlinburg")
    }

    @Test
    fun `normalizeTitle handles ampersand`() {
        assertThat(Game.normalizeTitle("Railways & Robber Barons"))
            .isEqualTo("railways robber barons")
    }

    @Test
    fun `normalizeTitle handles exclamation and question marks`() {
        assertThat(Game.normalizeTitle("Guess Who?"))
            .isEqualTo("guess who")
        assertThat(Game.normalizeTitle("Sorry!"))
            .isEqualTo("sorry")
    }
}
