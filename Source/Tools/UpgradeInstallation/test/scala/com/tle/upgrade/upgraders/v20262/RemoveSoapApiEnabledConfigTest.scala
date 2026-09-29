package com.tle.upgrade.upgraders.v20262

import com.tle.upgrade.upgraders.{OeqDirs, UpgraderTest}

import java.nio.file.{Files, Path}

class RemoveSoapApiEnabledConfigTest extends UpgraderTest("RemoveSoapApiEnabledConfigTest") {

  private val BeforeCommented =
    """some.existing.property = value
      |
      |###################################################################################################
      |# SOAP API (Deprecated)
      |###################################################################################################
      |# The legacy SOAP API is deprecated and will be removed in a future release.
      |# Only the Harvester SOAP service (/services/SoapHarvesterService) remains available
      |# by default. Set to true only if you still rely on the legacy SOAP API and have not
      |# yet migrated to the REST API.
      |#soapapi.enabled = false
      |
      |another.existing.property = value2
      |""".stripMargin

  private val BeforeUncommented =
    """some.existing.property = value
      |
      |###################################################################################################
      |# SOAP API (Deprecated)
      |###################################################################################################
      |# The legacy SOAP API is deprecated and will be removed in a future release.
      |# Only the Harvester SOAP service (/services/SoapHarvesterService) remains available
      |# by default. Set to true only if you still rely on the legacy SOAP API and have not
      |# yet migrated to the REST API.
      |soapapi.enabled = true
      |
      |another.existing.property = value2
      |""".stripMargin

  private val BeforeNoBlock =
    """some.existing.property = value
      |
      |another.existing.property = value2
      |""".stripMargin

  private val After =
    """some.existing.property = value
      |
      |
      |another.existing.property = value2
      |""".stripMargin

  describe("RemoveSoapApiEnabledConfig") {
    it("removes the soapapi.enabled block when it is at its shipped default (commented out)") {
      Given("an installation directory with the commented-out soapapi.enabled block")
      val installDir = setupInstallDir(BeforeCommented)

      When("the upgrader is run")
      runUpgrader(new RemoveSoapApiEnabledConfig(), installDir)

      Then("the block should be removed from optional-config.properties")
      assertConfigMatches(installDir, After)

      Then("no leftover temp file should remain in the config directory")
      assertOnlyOptionalConfigFileRemains(installDir)

      removeInstallDir(installDir)
    }

    it("removes the soapapi.enabled block when the property has been uncommented") {
      Given("an installation directory with an active (uncommented) soapapi.enabled property")
      val installDir = setupInstallDir(BeforeUncommented)

      When("the upgrader is run")
      runUpgrader(new RemoveSoapApiEnabledConfig(), installDir)

      Then("the block should be removed from optional-config.properties")
      assertConfigMatches(installDir, After)

      Then("no leftover temp file should remain in the config directory")
      assertOnlyOptionalConfigFileRemains(installDir)

      removeInstallDir(installDir)
    }

    it("does nothing when the block is not present") {
      Given("an installation directory without the soapapi.enabled block")
      val installDir = setupInstallDir(BeforeNoBlock)

      When("the upgrader is run")
      runUpgrader(new RemoveSoapApiEnabledConfig(), installDir)

      Then("optional-config.properties should be unchanged")
      assertConfigMatches(installDir, BeforeNoBlock)

      Then("no leftover temp file should remain in the config directory")
      assertOnlyOptionalConfigFileRemains(installDir)

      removeInstallDir(installDir)
    }
  }

  private def setupInstallDir(content: String): Path = {
    val OeqDirs(installDir, _, _) = setupOeqDirs()
    Files.writeString(optionalConfigPath(installDir), content)
    installDir
  }

  private def assertConfigMatches(installDir: Path, expectedContent: String): Unit = {
    val configContent = Files.readString(optionalConfigPath(installDir))

    normalizeLineEndings(configContent) shouldBe normalizeLineEndings(expectedContent)
  }

  /** The upgrader writes via a temp file in the same directory before atomically moving it over
    * optional-config.properties - this guards against that temp file ever being left behind.
    */
  private def assertOnlyOptionalConfigFileRemains(installDir: Path): Unit = {
    val configDir      = optionalConfigPath(installDir).getParent
    val remainingFiles = Files.list(configDir).toArray.map(_.toString)

    remainingFiles shouldBe Array(optionalConfigPath(installDir).toString)
  }
}
