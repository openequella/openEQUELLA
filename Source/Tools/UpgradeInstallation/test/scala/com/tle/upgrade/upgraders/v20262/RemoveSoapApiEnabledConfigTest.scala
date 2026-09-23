package com.tle.upgrade.upgraders.v20262

import com.tle.upgrade.upgraders.{OeqDirs, UpgraderTest}

import java.nio.file.{Files, Path}

class RemoveSoapApiEnabledConfigTest extends UpgraderTest("RemoveSoapApiEnabledConfigTest") {
  describe("RemoveSoapApiEnabledConfig") {
    it("removes the soapapi.enabled block when it is at its shipped default (commented out)") {
      Given("an installation directory with the commented-out soapapi.enabled block")
      val installDir = setupInstallDir("before_optional-config.properties")

      When("the upgrader is run")
      runUpgrader(new RemoveSoapApiEnabledConfig(), installDir)

      Then("the block should be removed from optional-config.properties")
      assertConfigMatches(installDir, "after_optional-config.properties")

      removeInstallDir(installDir)
    }

    it("removes the soapapi.enabled block when the property has been uncommented") {
      Given("an installation directory with an active (uncommented) soapapi.enabled property")
      val installDir = setupInstallDir("before_uncommented_optional-config.properties")

      When("the upgrader is run")
      runUpgrader(new RemoveSoapApiEnabledConfig(), installDir)

      Then("the block should be removed from optional-config.properties")
      assertConfigMatches(installDir, "after_optional-config.properties")

      removeInstallDir(installDir)
    }

    it("does nothing when the block is not present") {
      Given("an installation directory without the soapapi.enabled block")
      val installDir = setupInstallDir("before_no_block_optional-config.properties")

      When("the upgrader is run")
      runUpgrader(new RemoveSoapApiEnabledConfig(), installDir)

      Then("optional-config.properties should be unchanged")
      assertConfigMatches(installDir, "before_no_block_optional-config.properties")

      removeInstallDir(installDir)
    }
  }

  private def setupInstallDir(resourceFile: String): Path = {
    val OeqDirs(installDir, _, _) = setupOeqDirs()
    copyResourceFile(resourceFile, optionalConfigPath(installDir))
    installDir
  }

  private def assertConfigMatches(installDir: Path, expectedResourceFile: String): Unit = {
    val configContent   = Files.readString(optionalConfigPath(installDir))
    val expectedContent = readResourceFile(expectedResourceFile)

    normalizeLineEndings(configContent) shouldBe normalizeLineEndings(expectedContent)
  }
}
