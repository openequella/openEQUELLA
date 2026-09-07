package equellatests.pages

import com.codeborne.selenide.Condition.{clickable, hidden, textCaseSensitive, value, visible}
import com.codeborne.selenide.Selenide.$
import com.codeborne.selenide.Selectors.{byAttribute, byText}
import com.codeborne.selenide.ScrollIntoViewOptions
import com.tle.webtests.framework.PageContext
import equellatests.browserpage.NewTitledPage
import org.openqa.selenium.support.ui.ExpectedConditions
import org.openqa.selenium.{By, Keys, WebElement}

case class LoginNoticeEditorPage(ctx: PageContext)
    extends NewTitledPage("Login notice editor", "page/loginconfiguration") {
  private val SUCCESS_MSG  = "Saved successfully."
  private val IMAGE_NOTICE = "Image Test:"

  // Selenide's own default is 4s - shorter than anything else this suite waits on, and shorter
  // than a save that has to outlast two PUTs - so the waits below name the framework's configured
  // timeout instead.
  private val standardTimeout = ctx.getTestConfig.getStandardTimeout

  private val AriaLabel = "aria-label"

  private val saveButtonBy: By      = By.id("_saveButton")
  private val snackBarBy: By        = By.id("client-snackbar")
  private val postClearButtonBy: By = By.id("postClearButton")
  private val clearOkButtonBy: By   = By.id("okToClear")

  // TinyMCE's own dialog chrome, shared by the image and link dialogs - only ever one at a time.
  private val tinyMCEDialogBy: By     = By.className("tox-dialog")
  private val insertImageButtonBy: By = byAttribute(AriaLabel, "Insert/edit image")
  private val insertLinkButtonBy: By  = byAttribute(AriaLabel, "Insert/edit link")
  private val dialogSaveButtonBy: By  = byText("Save")
  private val dialogUrlFieldSelector  = "input[type='url']"
  private val dialogTextFieldSelector = "input[type='text']"

  private def preNoticeField: WebElement = findElementById("tinymce")

  private val preNoticeIFrameClassName: By = By.className("tox-edit-area__iframe")
  private def preNoticeIFrame: WebElement  = findElement(preNoticeIFrameClassName)

  private def postNoticeField: WebElement = findElementById("postNoticeField")

  private def switchToTinyMCEIFrame(): Unit = {
    waiter.until(ExpectedConditions.presenceOfElementLocated(preNoticeIFrameClassName))
    driver.switchTo().frame(preNoticeIFrame)
    // The body exists before TinyMCE has finished initialising; wait until the editor has marked
    // it editable so that keys typed into it actually insert text.
    waiter.until(
      ExpectedConditions.presenceOfElementLocated(
        By.cssSelector("body#tinymce[contenteditable='true']")
      )
    )
  }

  private def switchFromTinyMCEIFrame(): Unit = {
    driver.switchTo().defaultContent()
    waiter.until(
      ExpectedConditions.presenceOfElementLocated(By.xpath("//h5[text()='Login notice editor']"))
    )
  }

  private def clearAndPopulatePreNoticeField(notice: String): Unit = {
    switchToTinyMCEIFrame()
    // Required: sendKeys' implicit focus does not take keyboard focus into the editor iframe for
    // this contenteditable body, so without a real click first the keys are processed by the
    // top-level document - observed as the chord below selecting the entire page.
    preNoticeField.click()
    preNoticeField.sendKeys(Keys.chord(Keys.CONTROL, "a", Keys.BACK_SPACE))

    preNoticeField.sendKeys(notice)
    waitFor(ExpectedConditions.textToBePresentInElement(preNoticeField, notice))
  }

  private def openTinyMCEDialog(toolbarButtonBy: By): Unit = {
    $(toolbarButtonBy).shouldBe(clickable, standardTimeout).click()
    $(tinyMCEDialogBy).shouldBe(visible)
  }

  private def setTinyMCEDialogField(cssSelector: String, content: String): Unit = {
    val field = $(tinyMCEDialogBy).$(cssSelector).shouldBe(visible)
    // Select-all then type over the selection, as a user would, rather than Selenide's setValue:
    // that clears via injected JavaScript, and which of its two paths runs depends on
    // `fastSetValue`. TinyMCE seeds the link dialog's text field from the current selection, so
    // something has to replace what is already there - sendKeys alone would append to it.
    field.sendKeys(Keys.chord(Keys.CONTROL, "a", Keys.BACK_SPACE))
    field.sendKeys(content)
    field.shouldHave(value(content))
  }

  private def confirmTinyMCEDialog(): Unit = {
    $(tinyMCEDialogBy).$(dialogSaveButtonBy).shouldBe(clickable).click()
    waitForTinyMCEDialogToClose()
  }

  /** The dialog fades out over the Save button, so until it is gone a click aimed at Save is taken
    * by the backdrop instead.
    */
  private def waitForTinyMCEDialogToClose(): Unit =
    $(tinyMCEDialogBy).shouldBe(hidden, standardTimeout)

  /** Keyed on our own OK button rather than on MUI's dialog classes, which are the library's to
    * rename. While the dialog is still on screen its backdrop covers Save.
    */
  private def waitForClearDialogToClose(): Unit =
    $(clearOkButtonBy).shouldBe(hidden, standardTimeout)

  private def waitForSnackBar(content: String): Unit =
    $(snackBarBy).shouldHave(textCaseSensitive(content), standardTimeout)

  /** Clicks Save, once, after it has become usable.
    *
    * Save is disabled until there is something to save: `LoginNoticeConfigPage` binds
    * `saveButtonDisabled` to `!preventNav`, and `preventNav` only flips once TinyMCE's batched
    * change event has reached React. The editor iframe therefore shows typed text a little before
    * Save will accept a click, so clicking as soon as the text is visible can click a disabled
    * button - which does nothing, and looks exactly like a click that worked right up until the
    * wait for a snackbar nothing triggered times out.
    */
  private def clickSave(): Unit =
    $(saveButtonBy)
      .shouldBe(clickable, standardTimeout)
      // Save sits in the right-hand column near the top of the page, and a click only scrolls it
      // just far enough to be in view - which leaves it under the sticky app bar, where the Tasks
      // icon receives the click instead. Centring it in the viewport clears the bar. Note this is
      // still a native click rather than an Actions one, so a genuine interception is raised and
      // names the element in the way rather than being silently swallowed.
      .scrollIntoView(ScrollIntoViewOptions.instant().block(ScrollIntoViewOptions.Block.center))
      .click()

  def setPreLoginNotice(notice: String): Unit = {
    clearAndPopulatePreNoticeField(notice)
    switchFromTinyMCEIFrame()
    save()
  }

  def setPreLoginNoticeWithImageURL(imgURL: String): Unit = {
    clearAndPopulatePreNoticeField(IMAGE_NOTICE)
    switchFromTinyMCEIFrame()
    openTinyMCEDialog(insertImageButtonBy)
    setTinyMCEDialogField(dialogUrlFieldSelector, imgURL)
    confirmTinyMCEDialog()
  }

  def setPreLoginNoticeWithLinkURL(linkURL: String, linkText: String): Unit = {
    openTinyMCEDialog(insertLinkButtonBy)
    setTinyMCEDialogField(dialogUrlFieldSelector, linkURL)
    setTinyMCEDialogField(dialogTextFieldSelector, linkText)
    confirmTinyMCEDialog()
  }

  def clearPreLoginNotice(): Unit = {
    clearAndPopulatePreNoticeField("")
    switchFromTinyMCEIFrame()
    save()
  }

  def getPreNoticeFieldContents: String = {
    switchToTinyMCEIFrame()
    val text = preNoticeField.getText
    switchFromTinyMCEIFrame()
    text
  }

  def setPostLoginNotice(notice: String): Unit = {
    populatePostNoticeField(notice)
    save()
  }

  def clearPostLoginNotice(): Unit = {
    // Clear stays disabled until the existing notice has come back from the server, and the
    // confirmation dialog only enters the DOM once Clear has been clicked.
    $(postClearButtonBy).shouldBe(clickable, standardTimeout).click()
    $(clearOkButtonBy).shouldBe(clickable, standardTimeout).click()
    waitForClearDialogToClose()
    save()
  }

  def getPostNoticeFieldContents: String = {
    postNoticeField.getText
  }

  def populatePostNoticeField(notice: String): Unit = {
    postNoticeField.sendKeys(Keys.chord(Keys.CONTROL, "a", Keys.BACK_SPACE))
    postNoticeField.sendKeys(notice)
  }

  def save(): Unit = {
    clickSave()
    // Not cosmetic: the success snackbar is only opened after both the pre- and post-notice PUTs
    // have come back, so it is the point at which the save is known to have reached the server.
    waitForSnackBar(SUCCESS_MSG)
  }

  /** For content the server is expected to reject (422) rather than persist. */
  def saveExpectingRejection(errorMessage: String): Unit = {
    clickSave()
    waitForSnackBar(errorMessage)
  }
}
