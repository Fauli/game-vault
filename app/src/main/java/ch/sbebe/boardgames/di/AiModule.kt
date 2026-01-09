package ch.sbebe.boardgames.di

import ch.sbebe.boardgames.ai.AiVisionProvider
import ch.sbebe.boardgames.ai.claude.ClaudeVisionProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {

    @Binds
    @Singleton
    abstract fun bindAiVisionProvider(
        claudeVisionProvider: ClaudeVisionProvider
    ): AiVisionProvider
}
