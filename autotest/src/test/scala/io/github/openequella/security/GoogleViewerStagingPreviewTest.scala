package io.github.openequella.security

import com.tle.webtests.framework.PageContext
import equellatests.SingleSessionBrowserTest
import equellatests.instgen.fiveo.autoTestLogon
import equellatests.pages.wizard.ContributePage
import equellatests.sections.wizard.FileAttachmentEditPage
import org.apache.commons.httpclient.HttpStatus
import org.scalatest.funsuite.AnyFunSuite

import java.io.File
import java.net.URLDecoder
import java.net.URI
import java.net.http.HttpClient.Redirect
import java.net.http.HttpResponse.BodyHandlers
import java.net.http.{HttpClient, HttpRequest, HttpResponse}
import java.nio.charset.StandardCharsets
import scala.jdk.CollectionConverters._
import scala.jdk.OptionConverters._

/** Google's servers fetch a file to show it in Google's viewer, without the user's session. A file
  * in an unsaved item is only served to the session that owns its staging area, so Google gets a
  * signed URL for that one file instead.
  */
class GoogleViewerStagingPreviewTest extends AnyFunSuite with SingleSessionBrowserTest {

  private val COLLECTION    = "Navigation and Attachments"
  private val FILE_CONTROL  = 2
  private val GOOGLE_VIEWER = "googledocviewer"

  /** An SVG Google can show, and that would run a script if opened in a browser. */
  private val SVG = new File(getClass.getResource("scripted.svg").toURI)

  private val GOOGLE_VIEWER_SCHEME    = "https"
  private val GOOGLE_VIEWER_HOST      = "docs.google.com"
  private val GOOGLE_VIEWER_PATH      = "/viewer"
  private val GOOGLE_FILE_URL_PARAM   = "url"
  private val STAGING_TOKEN_PARAM     = "stagingToken"
  private val LOCATION_HEADER         = "Location"
  private val COOKIE_HEADER           = "Cookie"
  private val CONTENT_SECURITY_POLICY = "Content-Security-Policy"
  private val SANDBOX                 = "sandbox"
  private val QUERY_PARAM_SEPARATOR   = "&"
  private val NAME_VALUE_SEPARATOR    = "="
  private val COOKIE_SEPARATOR        = "; "

  private val httpClient = HttpClient.newBuilder().followRedirects(Redirect.NEVER).build()

  browserTest("sends Google a signed URL for a file in an unsaved item")(autoTestLogon) { context =>
    val googleViewerUrl = getGoogleViewerUrl(context)

    assert(googleViewerUrl.getScheme == GOOGLE_VIEWER_SCHEME)
    assert(googleViewerUrl.getHost == GOOGLE_VIEWER_HOST)
    assert(googleViewerUrl.getPath == GOOGLE_VIEWER_PATH)
    // A staging token alone: no login token for the user rides along with it.
    assert(getQueryParams(getFileUrlForGoogle(googleViewerUrl)).keySet == Set(STAGING_TOKEN_PARAM))
  }

  browserTest("serves the signed URL without a session, sandboxed")(autoTestLogon) { context =>
    val fileUrl = getFileUrlForGoogle(getGoogleViewerUrl(context))

    val response = send(HttpRequest.newBuilder(fileUrl).build())

    assert(response.statusCode == HttpStatus.SC_OK)
    assert(response.headers.firstValue(CONTENT_SECURITY_POLICY).toScala.contains(SANDBOX))
  }

  /** Uploads the SVG to a new item, sets it to be viewed in Google's viewer, and follows its link
    * as far as the redirect to Google.
    */
  private def getGoogleViewerUrl(context: PageContext): URI = {
    val wizard  = ContributePage(context).load().openWizard(COLLECTION)
    val control = wizard.universalControl(FILE_CONTROL)
    control.uploadInline(SVG, control.attachNameWaiter(SVG.getName, false))
    val editPage = control
      .editResource(SVG.getName, new FileAttachmentEditPage(control).pageExpectation)
      .getOrElse(fail(s"No ${SVG.getName} in the file control"))
    editPage.viewer = Some(GOOGLE_VIEWER)
    editPage.save()
    getRedirect(context, control.getResourceUrl(SVG.getName))
  }

  private def getRedirect(context: PageContext, url: URI): URI = {
    val request  = HttpRequest.newBuilder(url).header(COOKIE_HEADER, getSessionCookies(context))
    val location = send(request.build()).headers.firstValue(LOCATION_HEADER).orElseThrow()
    URI.create(location)
  }

  private def getSessionCookies(context: PageContext): String =
    context.getDriver
      .manage()
      .getCookies
      .asScala
      .map(cookie => cookie.getName + NAME_VALUE_SEPARATOR + cookie.getValue)
      .mkString(COOKIE_SEPARATOR)

  private def getFileUrlForGoogle(googleViewerUrl: URI): URI =
    URI.create(getQueryParams(googleViewerUrl)(GOOGLE_FILE_URL_PARAM))

  private def getQueryParams(url: URI): Map[String, String] =
    url.getRawQuery
      .split(QUERY_PARAM_SEPARATOR)
      .map(_.split(NAME_VALUE_SEPARATOR, 2))
      .map { case Array(name, value) =>
        name -> URLDecoder.decode(value, StandardCharsets.UTF_8)
      }
      .toMap

  private def send(request: HttpRequest): HttpResponse[Void] =
    httpClient.send(request, BodyHandlers.discarding())
}
