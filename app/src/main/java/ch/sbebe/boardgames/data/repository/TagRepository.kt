package ch.sbebe.boardgames.data.repository

import ch.sbebe.boardgames.data.local.TagDao
import ch.sbebe.boardgames.data.local.entity.GameTagCrossRef
import ch.sbebe.boardgames.data.local.entity.TagEntity
import ch.sbebe.boardgames.domain.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TagRepository @Inject constructor(
    private val tagDao: TagDao
) {
    fun getAllTags(): Flow<List<Tag>> {
        return tagDao.getAllTags().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun getTagsForGame(gameId: String): Flow<List<Tag>> {
        return tagDao.getTagsForGame(gameId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun getTagsForGameOnce(gameId: String): List<Tag> {
        return tagDao.getTagsForGameOnce(gameId).map { it.toDomain() }
    }

    fun getGameIdsWithTag(tagId: String): Flow<List<String>> {
        return tagDao.getGameIdsWithTag(tagId)
    }

    fun getGameCountForTag(tagId: String): Flow<Int> {
        return tagDao.getGameCountForTag(tagId)
    }

    fun getGameTagMappings(): Flow<Map<String, Set<String>>> {
        return tagDao.getAllGameTagMappings().map { mappings ->
            mappings.groupBy { it.gameId }
                .mapValues { (_, refs) -> refs.map { it.tagId }.toSet() }
        }
    }

    suspend fun createTag(name: String, color: Long): Tag {
        val entity = TagEntity(
            id = UUID.randomUUID().toString(),
            name = name,
            color = color
        )
        tagDao.insertTag(entity)
        return entity.toDomain()
    }

    suspend fun updateTag(tag: Tag) {
        tagDao.updateTag(
            TagEntity(
                id = tag.id,
                name = tag.name,
                color = tag.color
            )
        )
    }

    suspend fun deleteTag(tagId: String) {
        tagDao.deleteTagById(tagId)
    }

    suspend fun addTagToGame(gameId: String, tagId: String) {
        tagDao.addTagToGame(GameTagCrossRef(gameId, tagId))
    }

    suspend fun removeTagFromGame(gameId: String, tagId: String) {
        tagDao.removeTagFromGame(GameTagCrossRef(gameId, tagId))
    }

    suspend fun setTagsForGame(gameId: String, tagIds: List<String>) {
        tagDao.removeAllTagsFromGame(gameId)
        tagIds.forEach { tagId ->
            tagDao.addTagToGame(GameTagCrossRef(gameId, tagId))
        }
    }

    suspend fun initializeDefaultTags() {
        val count = tagDao.getTagCount()
        if (count == 0) {
            tagDao.insertTags(TagEntity.DEFAULT_TAGS)
        }
    }

    private fun TagEntity.toDomain(): Tag {
        return Tag(
            id = id,
            name = name,
            color = color
        )
    }
}
