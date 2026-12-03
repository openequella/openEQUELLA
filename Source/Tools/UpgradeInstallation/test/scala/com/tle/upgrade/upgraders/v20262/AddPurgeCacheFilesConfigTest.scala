package com.tle.upgrade.upgraders.v20262

import com.dytech.edge.common.Constants
import com.tle.upgrade.upgraders.{OeqDirs, UpgraderTest}

import java.nio.file.{Files, Path}

class AddPurgeCacheFilesConfigTest extends UpgraderTest("AddPurgeCacheFilesConfigTest") {

  private val BEFORE =
    """some.existing.property = value
      |""".stripMargin

  private val AFTER =
    """some.existing.property = value
      |
      |# Hours a file in an institution's cache is kept before the daily Purge Cache Files task deletes
      |# it. Defaults to 24 hours if not set. Zero or less disables the task.
      |#com.tle.core.tasks.PurgeCacheFiles.maxAgeHours = 24
      |""".stripMargin

  describe("AddPurgeCacheFilesConfig") {
    it("appends the commented out maxAgeHours property to optional-config.properties") {
      Given("an installation whose optional-config.properties does not mention the property")
      val installDir = setupInstallDir(BEFORE)

      When("the upgrader is run")
      runUpgrader(new AddPurgeCacheFilesConfig(), installDir)

      Then("the property and its documentation should be appended")
      assertConfigMatches(installDir, AFTER)

      removeInstallDir(installDir)
    }
  }

  private def setupInstallDir(content: String): Path = {
    val OeqDirs(installDir, configDir, _) = setupOeqDirs()
    Files.writeString(configDir.resolve("mandatory-config.properties"), Constants.BLANK)
    Files.writeString(optionalConfigPath(installDir), content)
    installDir
  }

  private def assertConfigMatches(installDir: Path, expectedContent: String): Unit =
    normalizeLineEndings(Files.readString(optionalConfigPath(installDir))) shouldBe
      normalizeLineEndings(expectedContent)
}
