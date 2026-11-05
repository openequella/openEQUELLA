package io.github.openequella

import org.apache.commons.httpclient.HttpStatus
import org.scalatest.Assertion
import org.scalatest.Assertions.assertResult

/** Assertions shared across test suites. */
object Asserts {

  /** Asserts that a request succeeded with 200 OK.
    *
    * @param status
    *   The HTTP status the request returned.
    */
  def assertOk(status: Int): Assertion =
    assertResult(HttpStatus.SC_OK, "Expected the request to succeed")(status)

  /** Asserts that a request was refused with 403 Forbidden.
    *
    * @param status
    *   The HTTP status the request returned.
    */
  def assertForbidden(status: Int): Assertion =
    assertResult(HttpStatus.SC_FORBIDDEN, "Expected the request to be forbidden")(status)

  /** Asserts that a request was answered with 404 Not Found.
    *
    * @param status
    *   The HTTP status the request returned.
    */
  def assertNotFound(status: Int): Assertion =
    assertResult(HttpStatus.SC_NOT_FOUND, "Expected nothing to be found")(status)
}
