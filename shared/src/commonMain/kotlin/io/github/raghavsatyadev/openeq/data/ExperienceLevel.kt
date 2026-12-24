package io.github.raghavsatyadev.openeq.data

/** How much of the EQ desk the user wants to see. Asked in onboarding, changeable in Settings. */
enum class ExperienceLevel(
  val label: String,
  val summary: String,
) {
  BEGINNER("Beginner", "Describe the sound you want, see a simple chart, or import an EQ profile"),
  INTERMEDIATE("Intermediate", "Easy EQ sliders for bass, tilt and brightness, plus AI Taste"),
  ADVANCED("Advanced", "Full parametric EQ, AutoEQ target matching and every graph control");

  companion object {
    /** Used when the question was skipped, and for installs that predate it. */
    val DEFAULT = ADVANCED

    fun fromStorage(name: String?): ExperienceLevel? = entries.firstOrNull { it.name == name }
  }
}
