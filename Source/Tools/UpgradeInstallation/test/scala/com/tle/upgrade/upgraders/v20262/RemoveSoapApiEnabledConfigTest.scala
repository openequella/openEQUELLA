package com.tle.upgrade.upgraders.v20262

import com.tle.upgrade.upgraders.{OeqDirs, UpgraderTest}
import org.scalatest.prop.TableDrivenPropertyChecks._

import java.nio.file.{Files, Path}

class RemoveSoapApiEnabledConfigTest extends UpgraderTest("RemoveSoapApiEnabledConfigTest") {

  private val BEFORE_COMMENTED =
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

  private val BEFORE_UNCOMMENTED_TRUE =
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

  private val BEFORE_UNCOMMENTED_FALSE =
    """some.existing.property = value
      |
      |###################################################################################################
      |# SOAP API (Deprecated)
      |###################################################################################################
      |# The legacy SOAP API is deprecated and will be removed in a future release.
      |# Only the Harvester SOAP service (/services/SoapHarvesterService) remains available
      |# by default. Set to true only if you still rely on the legacy SOAP API and have not
      |# yet migrated to the REST API.
      |soapapi.enabled = false
      |
      |another.existing.property = value2
      |""".stripMargin

  private val BEFORE_WITHOUT_CONFIG_BLOCK =
    """some.existing.property = value
      |
      |another.existing.property = value2
      |""".stripMargin

  private val AFTER =
    """some.existing.property = value
      |
      |another.existing.property = value2
      |""".stripMargin

  describe("RemoveSoapApiEnabledConfig") {
    it("removes the soapapi.enabled block when it is at its shipped default (commented out)") {
      Given("an installation directory with the commented-out soapapi.enabled block")
      val installDir = setupInstallDir(BEFORE_COMMENTED)

      When("the upgrader is run")
      runUpgrader(new RemoveSoapApiEnabledConfig(), installDir)

      Then("the block should be removed from optional-config.properties")
      assertConfigMatches(installDir, AFTER)

      Then("no leftover temp file should remain in the config directory")
      assertOnlyOptionalConfigFileRemains(installDir)

      removeInstallDir(installDir)
    }

    it("removes the soapapi.enabled block when the property has been uncommented") {
      val cases = Table(
        ("value", "before"),
        ("true", BEFORE_UNCOMMENTED_TRUE),
        ("false", BEFORE_UNCOMMENTED_FALSE)
      )

      forAll(cases) { (value, before) =>
        Given(s"an installation directory with soapapi.enabled uncommented and set to $value")
        val installDir = setupInstallDir(before)

        When("the upgrader is run")
        runUpgrader(new RemoveSoapApiEnabledConfig(), installDir)

        Then("the block should be removed from optional-config.properties")
        assertConfigMatches(installDir, AFTER)

        Then("no leftover temp file should remain in the config directory")
        assertOnlyOptionalConfigFileRemains(installDir)

        removeInstallDir(installDir)
      }
    }

    it("does nothing when the block is not present") {
      Given("an installation directory without the soapapi.enabled block")
      val installDir = setupInstallDir(BEFORE_WITHOUT_CONFIG_BLOCK)

      When("the upgrader is run")
      runUpgrader(new RemoveSoapApiEnabledConfig(), installDir)

      Then("optional-config.properties should be unchanged")
      assertConfigMatches(installDir, BEFORE_WITHOUT_CONFIG_BLOCK)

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
