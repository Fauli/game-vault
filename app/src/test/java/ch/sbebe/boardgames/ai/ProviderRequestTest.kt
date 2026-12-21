package ch.sbebe.boardgames.ai

import ch.sbebe.boardgames.ai.claude.ClaudeApi
import ch.sbebe.boardgames.ai.openai.OpenAiApi
import ch.sbebe.boardgames.di.NetworkModule
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

class ProviderRequestTest {
    private val json = NetworkModule.provideJson()

    @Test
    fun `Claude sends a typed base64 image and text prompt`() {
        NetworkModule.provideHttpClient(json).use { client ->
            val api = ClaudeApi(client, json)
            val request = api.buildVisionRequest("AQID", "image/jpeg", "Identify games")
            val body = json.encodeToJsonElement(request).jsonObject
            val content = body.getValue("messages").jsonArray.single().jsonObject
                .getValue("content").jsonArray
            assertThat(body.getValue("model").jsonPrimitive.content).isEqualTo("claude-sonnet-4-6")
            assertThat(content.first()).isEqualTo(json.parseToJsonElement(
                """{"type":"image","source":{"type":"base64","media_type":"image/jpeg","data":"AQID"}}"""
            ))
            assertThat(content.last()).isEqualTo(json.parseToJsonElement(
                """{"type":"text","text":"Identify games"}"""
            ))
            assertThat(api.buildTextRequest("Describe a game").model).isEqualTo("claude-haiku-4-5-20251001")
        }
    }

    @Test
    fun `OpenAI requests omit the unused token limit and preserve image details`() {
        NetworkModule.provideHttpClient(json).use { client ->
            val api = OpenAiApi(client, json)
            val vision = api.buildVisionRequest("AQID", "image/jpeg", "Identify games")
            val body = json.encodeToJsonElement(vision).jsonObject
            val image = body.getValue("messages").jsonArray.single().jsonObject
                .getValue("content").jsonArray.first()
            assertThat(image).isEqualTo(json.parseToJsonElement(
                """{"type":"image_url","image_url":{"url":"data:image/jpeg;base64,AQID","detail":"high"}}"""
            ))
            assertThat(body.keys).contains("max_tokens")
            assertThat(body.keys).doesNotContain("max_completion_tokens")

            val text = api.buildTextRequest("Describe a game", OpenAiApi.MODEL_GPT5)
            val keys = json.encodeToJsonElement(text).jsonObject.keys
            assertThat(keys).contains("max_completion_tokens")
            assertThat(keys).doesNotContain("max_tokens")
        }
    }
}
