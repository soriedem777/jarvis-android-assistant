package com.druk.lmplayground.trynnity

/** A registered skill never gains Android access merely by being enabled. */
data class TrynnitySkill(
    val id: String,
    val title: String,
    val description: String,
    val requiredPermissions: Set<String> = emptySet(),
    val risk: AuditRisk = AuditRisk.READ_ONLY,
    val enabledByDefault: Boolean = false,
)

class SkillRegistry(initialSkills: Iterable<TrynnitySkill> = emptyList()) {
    private val skills = linkedMapOf<String, TrynnitySkill>()
    private val enabled = mutableSetOf<String>()

    init { initialSkills.forEach(::register) }

    @Synchronized fun register(skill: TrynnitySkill) {
        require(skill.id.matches(Regex("[a-z][a-z0-9_.-]{1,63}"))) { "Invalid skill id" }
        require(skill.title.isNotBlank() && skill.description.isNotBlank())
        require(skill.requiredPermissions.none(String::isBlank))
        require(skill.id !in skills) { "Skill already registered: ${skill.id}" }
        skills[skill.id] = skill
        if (skill.enabledByDefault) enabled += skill.id
    }

    @Synchronized fun setEnabled(skillId: String, value: Boolean) {
        require(skillId in skills) { "Unknown skill: $skillId" }
        if (value) enabled += skillId else enabled -= skillId
    }

    @Synchronized fun get(skillId: String): TrynnitySkill? = skills[skillId]
    @Synchronized fun all(): List<TrynnitySkill> = skills.values.toList()
    @Synchronized fun enabled(): List<TrynnitySkill> = skills.values.filter { it.id in enabled }
    @Synchronized fun available(grantedPermissions: Set<String>): List<TrynnitySkill> =
        skills.values.filter { it.id in enabled && grantedPermissions.containsAll(it.requiredPermissions) }
    @Synchronized fun missingPermissions(skillId: String, grantedPermissions: Set<String>): Set<String> =
        skills[skillId]?.requiredPermissions?.minus(grantedPermissions).orEmpty()
}
