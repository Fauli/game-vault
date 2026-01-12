package ch.sbebe.boardgames.ai

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Tests for parsing AI detection responses.
 *
 * AI models return JSON with detected board games, image quality info,
 * and suggestions. This parser must handle various response formats
 * robustly to avoid losing detection data.
 */
class DetectionParsingTest {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Internal response format that mirrors the AI response structure.
     * We test the full pipeline: raw JSON -> extraction -> parsing -> result.
     */
    @kotlinx.serialization.Serializable
    private data class TestDetectionResponse(
        val detections: List<TestDetectionItem>,
        @kotlinx.serialization.SerialName("image_quality")
        val imageQuality: TestImageQuality? = null,
        val suggestions: List<String> = emptyList()
    )

    @kotlinx.serialization.Serializable
    private data class TestDetectionItem(
        val title: String,
        val confidence: Double
    )

    @kotlinx.serialization.Serializable
    private data class TestImageQuality(
        val blurry: Boolean = false,
        val glare: Boolean = false,
        @kotlinx.serialization.SerialName("too_dark")
        val tooDark: Boolean = false
    )

    private fun parseResponse(rawJson: String): AiDetectionResult {
        val extracted = JsonExtractor.extractJson(rawJson)
        val parsed = json.decodeFromString<TestDetectionResponse>(extracted)
        return AiDetectionResult(
            detections = parsed.detections.map { AiDetection(it.title, it.confidence) },
            imageQuality = parsed.imageQuality?.let {
                ImageQuality(it.blurry, it.glare, it.tooDark)
            },
            suggestions = parsed.suggestions
        )
    }

    // ==================== Valid Response Tests ====================

    @Test
    fun `parses full detection response`() {
        val response = """
        {
          "detections": [
            {"title": "Catan", "confidence": 0.95},
            {"title": "Ticket to Ride", "confidence": 0.88}
          ],
          "image_quality": {
            "blurry": false,
            "glare": false,
            "too_dark": false
          },
          "suggestions": []
        }
        """

        val result = parseResponse(response)

        assertThat(result.detections).hasSize(2)
        assertThat(result.detections[0].title).isEqualTo("Catan")
        assertThat(result.detections[0].confidence).isWithin(0.01).of(0.95)
        assertThat(result.detections[1].title).isEqualTo("Ticket to Ride")
        assertThat(result.detections[1].confidence).isWithin(0.01).of(0.88)
        assertThat(result.imageQuality?.blurry).isFalse()
        assertThat(result.imageQuality?.glare).isFalse()
        assertThat(result.imageQuality?.tooDark).isFalse()
        assertThat(result.suggestions).isEmpty()
    }

    @Test
    fun `parses empty detections`() {
        val response = """{"detections": [], "suggestions": []}"""

        val result = parseResponse(response)

        assertThat(result.detections).isEmpty()
    }

    @Test
    fun `parses single detection`() {
        val response = """{"detections": [{"title": "Wingspan", "confidence": 0.92}]}"""

        val result = parseResponse(response)

        assertThat(result.detections).hasSize(1)
        assertThat(result.detections[0].title).isEqualTo("Wingspan")
    }

    @Test
    fun `parses many detections`() {
        val games = (1..20).map { """{"title": "Game $it", "confidence": 0.${80 + it % 20}}""" }
        val response = """{"detections": [${games.joinToString(",")}]}"""

        val result = parseResponse(response)

        assertThat(result.detections).hasSize(20)
    }

    // ==================== Image Quality Tests ====================

    @Test
    fun `parses blurry image quality`() {
        val response = """
        {
          "detections": [],
          "image_quality": {"blurry": true, "glare": false, "too_dark": false}
        }
        """

        val result = parseResponse(response)

        assertThat(result.imageQuality?.blurry).isTrue()
        assertThat(result.imageQuality?.glare).isFalse()
        assertThat(result.imageQuality?.tooDark).isFalse()
    }

    @Test
    fun `parses glare image quality`() {
        val response = """
        {
          "detections": [],
          "image_quality": {"blurry": false, "glare": true, "too_dark": false}
        }
        """

        val result = parseResponse(response)

        assertThat(result.imageQuality?.glare).isTrue()
    }

    @Test
    fun `parses too dark image quality`() {
        val response = """
        {
          "detections": [],
          "image_quality": {"blurry": false, "glare": false, "too_dark": true}
        }
        """

        val result = parseResponse(response)

        assertThat(result.imageQuality?.tooDark).isTrue()
    }

    @Test
    fun `parses multiple image quality issues`() {
        val response = """
        {
          "detections": [],
          "image_quality": {"blurry": true, "glare": true, "too_dark": true}
        }
        """

        val result = parseResponse(response)

        assertThat(result.imageQuality?.blurry).isTrue()
        assertThat(result.imageQuality?.glare).isTrue()
        assertThat(result.imageQuality?.tooDark).isTrue()
    }

    @Test
    fun `handles null image quality`() {
        val response = """{"detections": [], "image_quality": null}"""

        val result = parseResponse(response)

        assertThat(result.imageQuality).isNull()
    }

    @Test
    fun `handles missing image quality field`() {
        val response = """{"detections": []}"""

        val result = parseResponse(response)

        assertThat(result.imageQuality).isNull()
    }

    // ==================== Suggestions Tests ====================

    @Test
    fun `parses suggestions`() {
        val response = """
        {
          "detections": [],
          "suggestions": ["Take a clearer photo", "Try better lighting"]
        }
        """

        val result = parseResponse(response)

        assertThat(result.suggestions).containsExactly(
            "Take a clearer photo",
            "Try better lighting"
        )
    }

    @Test
    fun `handles empty suggestions`() {
        val response = """{"detections": [], "suggestions": []}"""

        val result = parseResponse(response)

        assertThat(result.suggestions).isEmpty()
    }

    @Test
    fun `handles missing suggestions field`() {
        val response = """{"detections": []}"""

        val result = parseResponse(response)

        assertThat(result.suggestions).isEmpty()
    }

    // ==================== Confidence Value Tests ====================

    @Test
    fun `parses high confidence values`() {
        val response = """{"detections": [{"title": "Test", "confidence": 1.0}]}"""

        val result = parseResponse(response)

        assertThat(result.detections[0].confidence).isEqualTo(1.0)
    }

    @Test
    fun `parses low confidence values`() {
        val response = """{"detections": [{"title": "Test", "confidence": 0.3}]}"""

        val result = parseResponse(response)

        assertThat(result.detections[0].confidence).isWithin(0.01).of(0.3)
    }

    @Test
    fun `parses zero confidence`() {
        val response = """{"detections": [{"title": "Test", "confidence": 0.0}]}"""

        val result = parseResponse(response)

        assertThat(result.detections[0].confidence).isEqualTo(0.0)
    }

    @Test
    fun `parses confidence as integer`() {
        // Some AI models might return 1 instead of 1.0
        val response = """{"detections": [{"title": "Test", "confidence": 1}]}"""

        val result = parseResponse(response)

        assertThat(result.detections[0].confidence).isEqualTo(1.0)
    }

    // ==================== Title Tests ====================

    @Test
    fun `parses titles with special characters`() {
        val response = """{"detections": [{"title": "Tzolk'in: The Mayan Calendar", "confidence": 0.9}]}"""

        val result = parseResponse(response)

        assertThat(result.detections[0].title).isEqualTo("Tzolk'in: The Mayan Calendar")
    }

    @Test
    fun `parses titles with unicode`() {
        val response = """{"detections": [{"title": "Caf\u00e9 International", "confidence": 0.85}]}"""

        val result = parseResponse(response)

        assertThat(result.detections[0].title).isEqualTo("Caf\u00e9 International")
    }

    @Test
    fun `parses titles with numbers`() {
        val response = """{"detections": [{"title": "7 Wonders", "confidence": 0.95}]}"""

        val result = parseResponse(response)

        assertThat(result.detections[0].title).isEqualTo("7 Wonders")
    }

    @Test
    fun `parses empty title`() {
        val response = """{"detections": [{"title": "", "confidence": 0.5}]}"""

        val result = parseResponse(response)

        assertThat(result.detections[0].title).isEmpty()
    }

    // ==================== Unknown Fields Tests ====================

    @Test
    fun `ignores unknown fields in response`() {
        val response = """
        {
          "detections": [{"title": "Test", "confidence": 0.9, "unknown_field": "value"}],
          "extra_field": 123
        }
        """

        val result = parseResponse(response)

        assertThat(result.detections).hasSize(1)
        assertThat(result.detections[0].title).isEqualTo("Test")
    }

    @Test
    fun `ignores unknown fields in image quality`() {
        val response = """
        {
          "detections": [],
          "image_quality": {"blurry": false, "glare": false, "too_dark": false, "extra": true}
        }
        """

        val result = parseResponse(response)

        assertThat(result.imageQuality).isNotNull()
    }

    // ==================== Real-World Response Tests ====================

    @Test
    fun `parses typical Claude response with explanation`() {
        val response = """Based on my analysis of the image:

{
  "detections": [
    {"title": "Wingspan", "confidence": 0.95},
    {"title": "Azul", "confidence": 0.88},
    {"title": "Catan", "confidence": 0.72}
  ],
  "image_quality": {
    "blurry": false,
    "glare": false,
    "too_dark": false
  },
  "suggestions": []
}

I was able to identify 3 games clearly."""

        val result = parseResponse(response)

        assertThat(result.detections).hasSize(3)
        assertThat(result.detections.map { it.title })
            .containsExactly("Wingspan", "Azul", "Catan")
    }

    @Test
    fun `parses response with image quality issues and suggestions`() {
        val response = """
        {
          "detections": [
            {"title": "Catan", "confidence": 0.55}
          ],
          "image_quality": {
            "blurry": true,
            "glare": false,
            "too_dark": true
          },
          "suggestions": [
            "The image is blurry, try holding the camera steady",
            "The lighting is too dim, try adding more light"
          ]
        }
        """

        val result = parseResponse(response)

        assertThat(result.detections).hasSize(1)
        assertThat(result.detections[0].confidence).isLessThan(0.6)
        assertThat(result.imageQuality?.blurry).isTrue()
        assertThat(result.imageQuality?.tooDark).isTrue()
        assertThat(result.suggestions).hasSize(2)
    }

    // ==================== Error Cases ====================

    @Test
    fun `throws on missing detections field`() {
        val response = """{"suggestions": []}"""

        assertThrows(Exception::class.java) {
            parseResponse(response)
        }
    }

    @Test
    fun `throws on malformed JSON`() {
        val response = """{detections: not valid json}"""

        assertThrows(Exception::class.java) {
            parseResponse(response)
        }
    }

    @Test
    fun `throws on wrong type for detections`() {
        val response = """{"detections": "not an array"}"""

        assertThrows(Exception::class.java) {
            parseResponse(response)
        }
    }

    @Test
    fun `throws on missing title in detection`() {
        val response = """{"detections": [{"confidence": 0.9}]}"""

        assertThrows(Exception::class.java) {
            parseResponse(response)
        }
    }

    @Test
    fun `throws on missing confidence in detection`() {
        val response = """{"detections": [{"title": "Test"}]}"""

        assertThrows(Exception::class.java) {
            parseResponse(response)
        }
    }
}
