package io.github.raghavsatyadev.openeq.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/** The app under test: the `benchmark` build passed in by the Gradle plugin. */
val targetPackage: String
  get() =
    InstrumentationRegistry.getArguments().getString("targetAppId")
      ?: error("targetAppId missing; run through the baselineprofile Gradle tasks")

/** Cold start to the first frame of whatever the app opens on (onboarding on a fresh install). */
fun MacrobenchmarkScope.coldStart() {
  pressHome()
  startActivityAndWait()
  device.wait(Until.hasObject(By.pkg(packageName).depth(0)), 5_000)
  device.waitForIdle()
}

/**
 * The first-run intro is skippable at every step; a fresh benchmark install always opens on it.
 * Fails when Studio never follows, so a blocked run doesn't ship a profile without the main screens.
 */
fun MacrobenchmarkScope.skipOnboardingIfShown() {
  // The intro shows on the first launch, the logs prompt on the one after it.
  listOf("Skip", "Not now").forEach { label ->
    val button = By.text(label)
    if (device.wait(Until.hasObject(button), 4_000)) onFresh(button) { it.click() }
    device.waitForIdle()
  }
  check(device.wait(Until.hasObject(By.text("Studio")), 8_000)) { "Studio never appeared" }
}

/**
 * Taps a tab of the bottom bar / rail by its label (a labelled item hides the description of its icon).
 */
fun MacrobenchmarkScope.openTab(label: String) {
  val tab = By.text(label)
  check(device.wait(Until.hasObject(tab), 8_000) && onFresh(tab) { it.click() }) {
    "Tab not on screen: $label"
  }
  device.waitForIdle()
}

/**
 * Scrolls whatever list the screen has down and back up; falls back to raw swipes when none is
 * exposed.
 */
fun MacrobenchmarkScope.scrollScreen(repeats: Int = 2) {
  repeat(repeats) { scrollOnce(Direction.DOWN) }
  repeat(repeats) { scrollOnce(Direction.UP) }
}

private fun MacrobenchmarkScope.scrollOnce(direction: Direction) {
  val flung =
    onFresh(By.scrollable(true)) {
      it.setGestureMargin(device.displayWidth / 5)
      it.fling(direction)
    }
  if (!flung) {
    val x = device.displayWidth / 2
    val h = device.displayHeight
    val (from, to) = if (direction == Direction.DOWN) h * 3 / 4 to h / 4 else h / 4 to h * 3 / 4
    device.swipe(x, from, x, to, 20)
  }
  device.waitForIdle()
}

/**
 * Finds the object afresh for every try: a recomposition or screen transition between the find and
 * the gesture leaves a held UiObject2 stale. False when nothing matches.
 */
private fun MacrobenchmarkScope.onFresh(
  selector: BySelector,
  action: (UiObject2) -> Unit,
): Boolean {
  repeat(3) {
    val target = device.findObject(selector) ?: return false
    try {
      action(target)
      return true
    } catch (_: StaleObjectException) {
      device.waitForIdle()
    }
  }
  return false
}

/** CUJ 1: Studio, the frequency graph and the editor below it. */
fun MacrobenchmarkScope.studioScrollJourney() {
  openTab("Studio")
  scrollScreen()
}

/** CUJ 2: Library, the saved profiles and the IEM and target curve lists. */
fun MacrobenchmarkScope.libraryJourney() {
  openTab("Library")
  scrollScreen()
  openTab("Studio")
}

/** CUJ 3: Devices, then Settings. Never links, reads or writes a DAC. */
fun MacrobenchmarkScope.devicesAndSettingsJourney() {
  openTab("Devices")
  scrollScreen()
  openTab("Settings")
  scrollScreen(repeats = 3)
  openTab("Studio")
}
