package ch.sbebe.boardgames.ai

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Tests for JSON extraction from AI response text.
 *
 * AI models sometimes return JSON wrapped in explanatory text or markdown.
 * The extractor must robustly find and extract the JSON object.
 *
 * This is CRITICAL functionality - parsing failures mean lost detections
 * and a broken user experience during scanning.
 */
class JsonExtractionTest {

    // ==================== Clean JSON Tests ====================

    @Test
    fun `extracts clean JSON object`() {
        val json = """{"detections": []}"""
        assertThat(JsonExtractor.extractJson(json)).isEqualTo(json)
    }

    @Test
    fun `extracts clean JSON with nested objects`() {
        val json = """{"a": {"b": {"c": 1}}}"""
        assertThat(JsonExtractor.extractJson(json)).isEqualTo(json)
    }

    @Test
    fun `extracts clean JSON with arrays`() {
        val json = """{"detections": [{"title": "Catan", "confidence": 0.95}]}"""
        assertThat(JsonExtractor.extractJson(json)).isEqualTo(json)
    }

    @Test
    fun `extracts JSON with whitespace padding`() {
        val json = """  {"key": "value"}  """
        assertThat(JsonExtractor.extractJson(json)).isEqualTo("""{"key": "value"}""")
    }

    // ==================== JSON with Surrounding Text ====================

    @Test
    fun `extracts JSON with leading text`() {
        val text = """Here is the result: {"detections": []}"""
        assertThat(JsonExtractor.extractJson(text)).isEqualTo("""{"detections": []}""")
    }

    @Test
    fun `extracts JSON with trailing text`() {
        val text = """{"detections": []} End of response."""
        assertThat(JsonExtractor.extractJson(text)).isEqualTo("""{"detections": []}""")
    }

    @Test
    fun `extracts JSON surrounded by text`() {
        val text = """I found the following games: {"detections": [{"title": "Catan"}]} Hope this helps!"""
        assertThat(JsonExtractor.extractJson(text)).isEqualTo("""{"detections": [{"title": "Catan"}]}""")
    }

    @Test
    fun `extracts JSON with newlines around it`() {
        val text = """
            Here are the detections:
            {"detections": []}
            Done.
        """
        assertThat(JsonExtractor.extractJson(text)).isEqualTo("""{"detections": []}""")
    }

    // ==================== Markdown Code Block Tests ====================

    @Test
    fun `extracts JSON from markdown code block`() {
        val text = """```json
{"detections": []}
```"""
        assertThat(JsonExtractor.extractJson(text)).isEqualTo("""{"detections": []}""")
    }

    @Test
    fun `extracts JSON from generic markdown code block`() {
        val text = """```
{"key": "value"}
```"""
        assertThat(JsonExtractor.extractJson(text)).isEqualTo("""{"key": "value"}""")
    }

    @Test
    fun `extracts JSON from markdown with explanation`() {
        val text = """Here's the analysis:
```json
{"detections": [{"title": "Wingspan", "confidence": 0.9}]}
```
I identified one game."""
        assertThat(JsonExtractor.extractJson(text))
            .isEqualTo("""{"detections": [{"title": "Wingspan", "confidence": 0.9}]}""")
    }

    // ==================== Nested Braces Tests ====================

    @Test
    fun `handles deeply nested objects`() {
        val json = """{"level1": {"level2": {"level3": {"value": 42}}}}"""
        assertThat(JsonExtractor.extractJson(json)).isEqualTo(json)
    }

    @Test
    fun `handles arrays of objects`() {
        val json = """{"items": [{"a": 1}, {"b": 2}, {"c": 3}]}"""
        assertThat(JsonExtractor.extractJson(json)).isEqualTo(json)
    }

    @Test
    fun `handles strings containing braces`() {
        val json = """{"text": "This has {curly} braces inside"}"""
        // Note: This will extract from first { to last }, which is correct
        assertThat(JsonExtractor.extractJson(json)).isEqualTo(json)
    }

    // ==================== Real AI Response Examples ====================

    @Test
    fun `extracts typical Claude detection response`() {
        val response = """{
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
}"""
        val extracted = JsonExtractor.extractJson(response)
        assertThat(extracted).startsWith("{")
        assertThat(extracted).endsWith("}")
        assertThat(extracted).contains("Catan")
        assertThat(extracted).contains("Ticket to Ride")
    }

    @Test
    fun `extracts response with AI explanation prefix`() {
        val response = """Based on my analysis of the image, I can identify the following board games:

{"detections": [{"title": "Wingspan", "confidence": 0.92}], "image_quality": null, "suggestions": ["Take a clearer photo"]}

Let me know if you need anything else!"""

        val extracted = JsonExtractor.extractJson(response)
        assertThat(extracted).contains("Wingspan")
        assertThat(extracted).contains("suggestions")
    }

    // ==================== Error Cases ====================

    @Test
    fun `throws ParseError for empty string`() {
        val exception = assertThrows(AiError.ParseError::class.java) {
            JsonExtractor.extractJson("")
        }
        assertThat(exception.message).contains("No valid JSON")
    }

    @Test
    fun `throws ParseError for whitespace only`() {
        val exception = assertThrows(AiError.ParseError::class.java) {
            JsonExtractor.extractJson("   \n\t  ")
        }
        assertThat(exception.message).contains("No valid JSON")
    }

    @Test
    fun `throws ParseError for text without JSON`() {
        val exception = assertThrows(AiError.ParseError::class.java) {
            JsonExtractor.extractJson("No JSON here, just plain text.")
        }
        assertThat(exception.message).contains("No valid JSON")
    }

    @Test
    fun `throws ParseError for unclosed brace`() {
        // Only has opening brace, no closing
        val exception = assertThrows(AiError.ParseError::class.java) {
            JsonExtractor.extractJson("{unclosed object")
        }
        assertThat(exception.message).contains("No valid JSON")
    }

    @Test
    fun `throws ParseError for closing brace before opening`() {
        val exception = assertThrows(AiError.ParseError::class.java) {
            JsonExtractor.extractJson("} before {")
        }
        assertThat(exception.message).contains("No valid JSON")
    }

    @Test
    fun `throws ParseError for only closing brace`() {
        val exception = assertThrows(AiError.ParseError::class.java) {
            JsonExtractor.extractJson("}")
        }
        assertThat(exception.message).contains("No valid JSON")
    }

    @Test
    fun `throws ParseError for only opening brace`() {
        val exception = assertThrows(AiError.ParseError::class.java) {
            JsonExtractor.extractJson("{")
        }
        assertThat(exception.message).contains("No valid JSON")
    }

    // ==================== Edge Cases ====================

    @Test
    fun `handles minimal JSON object`() {
        assertThat(JsonExtractor.extractJson("{}")).isEqualTo("{}")
    }

    @Test
    fun `handles JSON with unicode`() {
        val json = """{"title": "Caf\u00e9 International"}"""
        assertThat(JsonExtractor.extractJson(json)).isEqualTo(json)
    }

    @Test
    fun `handles JSON with escaped quotes`() {
        val json = """{"title": "He said \"hello\""}"""
        assertThat(JsonExtractor.extractJson(json)).isEqualTo(json)
    }

    @Test
    fun `handles JSON with newlines in strings`() {
        val json = """{"description": "Line 1\nLine 2"}"""
        assertThat(JsonExtractor.extractJson(json)).isEqualTo(json)
    }
}
