package equellatests.tests

import equellatests.GlobalConfig
import io.github.openequella.rest.AuthHelper
import org.apache.commons.httpclient.methods.GetMethod
import org.apache.commons.httpclient.{HttpClient, HttpStatus}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks.forAll
import org.scalatest.prop.Tables.Table

import java.nio.charset.StandardCharsets
import java.util.{Base64, UUID}

class LoginThrottleApiTest extends AnyFunSuite with Matchers {

  private val ScTooManyRequests = 429

  private val institutionUrl = GlobalConfig.testConfig.getInstitutionUrl("rest")

  private def unusedUsername(): String = s"throttle-test-${UUID.randomUUID()}"

  /** Attempts a login with the wrong password through `api/auth/login`. */
  private def attemptAuthLogin(username: String): Int = {
    val client = new HttpClient
    val method = new AuthHelper(institutionUrl).buildLoginMethod(username, "not-the-password")

    try {
      client.executeMethod(method)
    } finally method.releaseConnection()
  }

  /** Attempts a feed request authenticated with HTTP Basic and the wrong password. The feeds
    * servlet checks credentials itself rather than going through `api/auth/login`.
    */
  private def attemptFeedRequest(username: String): Int = {
    val client      = new HttpClient
    val method      = new GetMethod(s"${institutionUrl}feed?auth=basic&feed=atom_1.0&path=/")
    val credentials =
      Base64.getEncoder.encodeToString(
        s"$username:not-the-password".getBytes(StandardCharsets.UTF_8)
      )
    method.setRequestHeader("Authorization", s"Basic $credentials")

    try {
      client.executeMethod(method)
    } finally method.releaseConnection()
  }

  private val passwordEndpoints = Table(
    ("endpoint", "attempt"),
    ("api/auth/login", attemptAuthLogin _),
    ("the feeds servlet", attemptFeedRequest _)
  )

  test("repeated failures are eventually answered with 429") {
    forAll(passwordEndpoints) { (endpoint, attempt) =>
      val username = unusedUsername()

      // The shipped configuration allows 5 attempts: the 5th failure earns the first delay, so the
      // 6th attempt is refused.
      val statuses = (1 to 6).map(_ => attempt(username))

      withClue(s"$endpoint returned $statuses: ") {
        statuses.init.toSet shouldBe Set(HttpStatus.SC_UNAUTHORIZED)
        statuses.last shouldBe ScTooManyRequests
      }
    }
  }

  test("a throttled attempt is refused immediately rather than waiting out the backoff") {
    // How long a refused attempt is allowed to take. Half the 2 second shortest delay: far above a
    // normal reply, which takes milliseconds, and far below a slept one.
    val RefusalBudgetMs = 1000L
    val username        = unusedUsername()

    // Spend the allowance, leaving the next attempt to be refused.
    (1 to 5).foreach(_ => attemptAuthLogin(username))

    val startedAt = System.nanoTime()
    val status    = attemptAuthLogin(username)
    val elapsedMs = (System.nanoTime() - startedAt) / 1000000

    status shouldBe ScTooManyRequests

    // A refused attempt must come back straight away instead of being held. If it was
    // held, then a burst of failures would cause request-thread starvation, which would
    // stop anyone using the site at all.
    withClue(s"a rejected attempt took ${elapsedMs}ms: ") {
      elapsedMs should be < RefusalBudgetMs
    }
  }
}
