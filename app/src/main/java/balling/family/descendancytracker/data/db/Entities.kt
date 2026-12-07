package balling.family.descendancytracker.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * These tables match the desktop SchemaMigrator column for column and in the same order, so the
 * desktop's `INSERT INTO person SELECT * FROM imported.person` keeps working. Android-only columns
 * are appended at the end of each table; add the same columns to the desktop app to keep backups
 * symmetric.
 */

@Entity(
    tableName = "person",
    indices = [
        Index(value = ["stable_uuid"], unique = true, name = "idx_person_stable_uuid"),
        Index(value = ["is_deleted", "surname", "given_names", "preferred_name"], name = "idx_person_active_name"),
    ],
)
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "person_id") val personId: Long = 0,
    @ColumnInfo(name = "stable_uuid") val stableUuid: String,
    @ColumnInfo(name = "fs_pid") val fsPid: String?,
    @ColumnInfo(name = "preferred_name") val preferredName: String,
    @ColumnInfo(name = "given_names") val givenNames: String?,
    @ColumnInfo(name = "surname") val surname: String?,
    @ColumnInfo(name = "sex", defaultValue = "'UNKNOWN'") val sex: String,
    @ColumnInfo(name = "is_living", defaultValue = "0") val isLiving: Boolean,
    @ColumnInfo(name = "birth_date_text") val birthDateText: String?,
    @ColumnInfo(name = "death_date_text") val deathDateText: String?,
    @ColumnInfo(name = "birth_date_precision", defaultValue = "'UNKNOWN'") val birthDatePrecision: String,
    @ColumnInfo(name = "death_date_precision", defaultValue = "'UNKNOWN'") val deathDatePrecision: String,
    @ColumnInfo(name = "reviewed_status", defaultValue = "'NOT_REVIEWED'") val reviewedStatus: String,
    @ColumnInfo(name = "last_reviewed_on") val lastReviewedOn: String?,
    @ColumnInfo(name = "stewardship_status", defaultValue = "'UNASSIGNED'") val stewardshipStatus: String,
    @ColumnInfo(name = "notes") val notes: String?,
    @ColumnInfo(name = "is_root", defaultValue = "0") val isRoot: Boolean,
    @ColumnInfo(name = "is_deleted", defaultValue = "0") val isDeleted: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: String?,
    @ColumnInfo(name = "version", defaultValue = "1") val version: Int,
    @ColumnInfo(name = "sync_status", defaultValue = "'LOCAL_ONLY'") val syncStatus: String,
    @ColumnInfo(name = "last_synced_at") val lastSyncedAt: String?,
    @ColumnInfo(name = "last_modified_by_device") val lastModifiedByDevice: String?,
    // Android additions.
    @ColumnInfo(name = "birth_place") val birthPlace: String?,
    @ColumnInfo(name = "death_place") val deathPlace: String?,
    @ColumnInfo(name = "confirmed_no_children", defaultValue = "0") val confirmedNoChildren: Boolean,
    @ColumnInfo(name = "confirmed_no_spouse", defaultValue = "0") val confirmedNoSpouse: Boolean,
    @ColumnInfo(name = "non_blood_relative", defaultValue = "0") val nonBloodRelative: Boolean,
    @ColumnInfo(name = "no_more_findable", defaultValue = "0") val noMoreFindable: Boolean,
    @ColumnInfo(name = "children_listed", defaultValue = "'UNKNOWN'") val childrenListed: String = "UNKNOWN",
)

@Entity(
    tableName = "parent_child_link",
    foreignKeys = [
        ForeignKey(entity = PersonEntity::class, parentColumns = ["person_id"], childColumns = ["parent_person_id"]),
        ForeignKey(entity = PersonEntity::class, parentColumns = ["person_id"], childColumns = ["child_person_id"]),
    ],
    indices = [
        Index(value = ["stable_uuid"], unique = true, name = "idx_parent_child_stable_uuid"),
        Index(value = ["parent_person_id", "child_person_id"], unique = true, name = "idx_parent_child_unique"),
        Index(value = ["parent_person_id", "is_deleted", "child_order"], name = "idx_parent_child_parent"),
        Index(value = ["child_person_id", "is_deleted"], name = "idx_parent_child_child"),
    ],
)
data class ParentChildLinkEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "link_id") val linkId: Long = 0,
    @ColumnInfo(name = "stable_uuid") val stableUuid: String,
    @ColumnInfo(name = "parent_person_id") val parentPersonId: Long,
    @ColumnInfo(name = "child_person_id") val childPersonId: Long,
    @ColumnInfo(name = "child_order") val childOrder: Int?,
    @ColumnInfo(name = "notes") val notes: String?,
    @ColumnInfo(name = "is_deleted", defaultValue = "0") val isDeleted: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: String?,
    @ColumnInfo(name = "version", defaultValue = "1") val version: Int,
    @ColumnInfo(name = "sync_status", defaultValue = "'LOCAL_ONLY'") val syncStatus: String,
    @ColumnInfo(name = "last_synced_at") val lastSyncedAt: String?,
    @ColumnInfo(name = "last_modified_by_device") val lastModifiedByDevice: String?,
)

@Entity(
    tableName = "spouse_link",
    foreignKeys = [
        ForeignKey(entity = PersonEntity::class, parentColumns = ["person_id"], childColumns = ["person_a_id"]),
        ForeignKey(entity = PersonEntity::class, parentColumns = ["person_id"], childColumns = ["person_b_id"]),
    ],
    indices = [
        Index(value = ["stable_uuid"], unique = true, name = "idx_spouse_link_stable_uuid"),
        Index(value = ["person_a_id", "person_b_id"], unique = true, name = "idx_spouse_link_unique"),
        Index(value = ["person_a_id", "is_deleted"], name = "idx_spouse_link_person_a"),
        Index(value = ["person_b_id", "is_deleted"], name = "idx_spouse_link_person_b"),
    ],
)
data class SpouseLinkEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "spouse_link_id") val spouseLinkId: Long = 0,
    @ColumnInfo(name = "stable_uuid") val stableUuid: String,
    @ColumnInfo(name = "person_a_id") val personAId: Long,
    @ColumnInfo(name = "person_b_id") val personBId: Long,
    @ColumnInfo(name = "marriage_date_text") val marriageDateText: String?,
    @ColumnInfo(name = "marriage_notes") val marriageNotes: String?,
    @ColumnInfo(name = "sealing_to_spouse_status", defaultValue = "'UNKNOWN'") val sealingToSpouseStatus: String,
    @ColumnInfo(name = "sealing_status_date") val sealingStatusDate: String?,
    @ColumnInfo(name = "sealing_notes") val sealingNotes: String?,
    @ColumnInfo(name = "is_deleted", defaultValue = "0") val isDeleted: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: String?,
    @ColumnInfo(name = "version", defaultValue = "1") val version: Int,
    @ColumnInfo(name = "sync_status", defaultValue = "'LOCAL_ONLY'") val syncStatus: String,
    @ColumnInfo(name = "last_synced_at") val lastSyncedAt: String?,
    @ColumnInfo(name = "last_modified_by_device") val lastModifiedByDevice: String?,
    // Android addition.
    @ColumnInfo(name = "sealing_reserved", defaultValue = "0") val sealingReserved: Boolean,
)

@Entity(
    tableName = "person_ordinance_status",
    foreignKeys = [ForeignKey(entity = PersonEntity::class, parentColumns = ["person_id"], childColumns = ["person_id"])],
)
data class OrdinanceEntity(
    @PrimaryKey @ColumnInfo(name = "person_id") val personId: Long,
    @ColumnInfo(name = "baptism_status", defaultValue = "'UNKNOWN'") val baptismStatus: String,
    @ColumnInfo(name = "confirmation_status", defaultValue = "'UNKNOWN'") val confirmationStatus: String,
    @ColumnInfo(name = "initiatory_status", defaultValue = "'UNKNOWN'") val initiatoryStatus: String,
    @ColumnInfo(name = "endowment_status", defaultValue = "'UNKNOWN'") val endowmentStatus: String,
    @ColumnInfo(name = "sealed_to_parents_status", defaultValue = "'UNKNOWN'") val sealedToParentsStatus: String,
    @ColumnInfo(name = "ordinance_notes") val ordinanceNotes: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "version", defaultValue = "1") val version: Int,
    @ColumnInfo(name = "sync_status", defaultValue = "'LOCAL_ONLY'") val syncStatus: String,
    @ColumnInfo(name = "last_synced_at") val lastSyncedAt: String?,
    @ColumnInfo(name = "last_modified_by_device") val lastModifiedByDevice: String?,
    // Android additions: the reserved flag for each ordinance ("Reserved" = Open + reserved).
    @ColumnInfo(name = "baptism_reserved", defaultValue = "0") val baptismReserved: Boolean,
    @ColumnInfo(name = "confirmation_reserved", defaultValue = "0") val confirmationReserved: Boolean,
    @ColumnInfo(name = "initiatory_reserved", defaultValue = "0") val initiatoryReserved: Boolean,
    @ColumnInfo(name = "endowment_reserved", defaultValue = "0") val endowmentReserved: Boolean,
    @ColumnInfo(name = "sealed_to_parents_reserved", defaultValue = "0") val sealedToParentsReserved: Boolean,
)

/** New table: one person can hold several online records, not only a FamilySearch PID. */
@Entity(
    tableName = "external_link",
    foreignKeys = [ForeignKey(entity = PersonEntity::class, parentColumns = ["person_id"], childColumns = ["person_id"])],
    indices = [
        Index(value = ["stable_uuid"], unique = true, name = "idx_external_link_stable_uuid"),
        Index(value = ["person_id", "is_deleted"], name = "idx_external_link_person"),
    ],
)
data class ExternalLinkEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "external_link_id") val externalLinkId: Long = 0,
    @ColumnInfo(name = "stable_uuid") val stableUuid: String,
    @ColumnInfo(name = "person_id") val personId: Long,
    @ColumnInfo(name = "site", defaultValue = "'OTHER'") val site: String,
    @ColumnInfo(name = "value") val value: String,
    @ColumnInfo(name = "is_deleted", defaultValue = "0") val isDeleted: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: String?,
    @ColumnInfo(name = "version", defaultValue = "1") val version: Int,
    @ColumnInfo(name = "sync_status", defaultValue = "'LOCAL_ONLY'") val syncStatus: String,
)
