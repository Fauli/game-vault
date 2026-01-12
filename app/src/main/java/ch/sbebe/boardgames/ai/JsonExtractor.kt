package ch.sbebe.boardgames.ai

/**
 * Utility for extracting JSON objects from AI response text.
 *
 * AI models sometimes wrap JSON in explanatory text or markdown code blocks.
 * This extractor robustly finds the JSON object within such responses.
 */
object JsonExtractor {

    /**
     * Extracts a JSON object from text that may contain surrounding content.
     *
     * Handles cases like:
     * - Clean JSON: `{"key": "value"}`
     * - Surrounded by text: `Here is the result: {"key": "value"} End.`
     * - In markdown: ` ```json\n{"key": "value"}\n``` `
     *
     * @param text The raw text potentially containing JSON
     * @return The extracted JSON string
     * @throws AiError.ParseError if no valid JSON object is found
     */
    fun extractJson(text: String): String {
        val trimmed = text.trim()

        // Fast path: already clean JSON
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return trimmed
        }

        // Find the outermost JSON object
        val jsonStart = trimmed.indexOf("{")
        val jsonEnd = trimmed.lastIndexOf("}")

        if (jsonStart != -1 && jsonEnd != -1 && jsonEnd > jsonStart) {
            return trimmed.substring(jsonStart, jsonEnd + 1)
        }

        throw AiError.ParseError("No valid JSON found in response")
    }
}
