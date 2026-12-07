package balling.family.descendancytracker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FamilyDao {

    // People

    @Query("SELECT * FROM person WHERE is_deleted = 0")
    fun observeActivePeople(): Flow<List<PersonEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM person WHERE is_root = 1 AND is_deleted = 0)")
    suspend fun hasRoot(): Boolean

    @Query("SELECT * FROM person WHERE person_id = :id")
    suspend fun person(id: Long): PersonEntity?

    @Query("SELECT * FROM person WHERE stable_uuid = :uuid LIMIT 1")
    suspend fun personByUuid(uuid: String): PersonEntity?

    @Insert
    suspend fun insertPerson(person: PersonEntity): Long

    @Update
    suspend fun updatePerson(person: PersonEntity)

    @Query("UPDATE person SET is_deleted = 1, deleted_at = :now, updated_at = :now, version = version + 1 WHERE person_id = :id")
    suspend fun softDeletePerson(id: Long, now: String)

    @Query("UPDATE person SET is_deleted = 0, deleted_at = NULL, updated_at = :now, version = version + 1 WHERE person_id = :id")
    suspend fun restorePerson(id: Long, now: String)

    @Query("UPDATE person SET is_root = CASE WHEN person_id = :id THEN 1 ELSE 0 END, updated_at = CASE WHEN is_root != (person_id = :id) THEN :now ELSE updated_at END")
    suspend fun setRoot(id: Long, now: String)

    @Query("UPDATE person SET stewardship_status = :status, updated_at = :now, version = version + 1 WHERE person_id = :id")
    suspend fun setStewardship(id: Long, status: String, now: String)

    // Ordinances

    @Query("SELECT * FROM person_ordinance_status")
    fun observeOrdinances(): Flow<List<OrdinanceEntity>>

    @Query("SELECT * FROM person_ordinance_status WHERE person_id = :personId")
    suspend fun ordinances(personId: Long): OrdinanceEntity?

    @Upsert
    suspend fun upsertOrdinances(entity: OrdinanceEntity)

    // Parent–child links

    @Query("SELECT * FROM parent_child_link WHERE is_deleted = 0")
    fun observeActiveParentLinks(): Flow<List<ParentChildLinkEntity>>

    @Query("SELECT * FROM parent_child_link WHERE parent_person_id = :parentId AND child_person_id = :childId")
    suspend fun parentLink(parentId: Long, childId: Long): ParentChildLinkEntity?

    @Insert
    suspend fun insertParentLink(link: ParentChildLinkEntity): Long

    @Update
    suspend fun updateParentLink(link: ParentChildLinkEntity)

    @Query("UPDATE parent_child_link SET is_deleted = 1, deleted_at = :now, updated_at = :now, version = version + 1 WHERE link_id = :id")
    suspend fun softDeleteParentLink(id: Long, now: String)

    // Spouse links

    @Query("SELECT * FROM spouse_link WHERE is_deleted = 0")
    fun observeActiveSpouseLinks(): Flow<List<SpouseLinkEntity>>

    @Query("SELECT * FROM spouse_link WHERE spouse_link_id = :id")
    suspend fun spouseLink(id: Long): SpouseLinkEntity?

    @Query("SELECT * FROM spouse_link WHERE (person_a_id = :a AND person_b_id = :b) OR (person_a_id = :b AND person_b_id = :a)")
    suspend fun spouseLinkBetween(a: Long, b: Long): SpouseLinkEntity?

    @Insert
    suspend fun insertSpouseLink(link: SpouseLinkEntity): Long

    @Update
    suspend fun updateSpouseLink(link: SpouseLinkEntity)

    @Query("UPDATE spouse_link SET is_deleted = 1, deleted_at = :now, updated_at = :now, version = version + 1 WHERE spouse_link_id = :id")
    suspend fun softDeleteSpouseLink(id: Long, now: String)

    // External links

    @Query("SELECT * FROM external_link WHERE is_deleted = 0")
    fun observeActiveExternalLinks(): Flow<List<ExternalLinkEntity>>

    @Query("SELECT * FROM external_link WHERE person_id = :personId AND is_deleted = 0")
    suspend fun externalLinks(personId: Long): List<ExternalLinkEntity>

    @Insert
    suspend fun insertExternalLink(link: ExternalLinkEntity): Long

    @Query("UPDATE external_link SET is_deleted = 1, deleted_at = :now, updated_at = :now, version = version + 1 WHERE external_link_id = :id")
    suspend fun softDeleteExternalLink(id: Long, now: String)

    // Test-data reset

    @Query("DELETE FROM external_link") suspend fun deleteAllExternalLinks()
    @Query("DELETE FROM person_ordinance_status") suspend fun deleteAllOrdinances()
    @Query("DELETE FROM parent_child_link") suspend fun deleteAllParentLinks()
    @Query("DELETE FROM spouse_link") suspend fun deleteAllSpouseLinks()
    @Query("DELETE FROM person") suspend fun deleteAllPeople()
}
