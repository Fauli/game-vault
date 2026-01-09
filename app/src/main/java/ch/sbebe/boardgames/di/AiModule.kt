package ch.sbebe.boardgames.di

import ch.sbebe.boardgames.ai.AiVisionProvider
import ch.sbebe.boardgames.ai.claude.ClaudeVisionProvider
import ch.sbebe.boardgames.ai.openai.OpenAiVisionProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AiModule {

    @Provides
    @Singleton
    @Named("claude")
    fun provideClaudeVisionProvider(
        provider: ClaudeVisionProvider
    ): AiVisionProvider = provider

    @Provides
    @Singleton
    @Named("openai")
    fun provideOpenAiVisionProvider(
        provider: OpenAiVisionProvider
    ): AiVisionProvider = provider
}
