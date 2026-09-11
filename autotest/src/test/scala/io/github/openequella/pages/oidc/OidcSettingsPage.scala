/*
 * Licensed to The Apereo Foundation under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * The Apereo Foundation licenses this file to you under the Apache License,
 * Version 2.0, (the "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.openequella.pages.oidc

import com.codeborne.selenide.Condition.{
  checked,
  clickable,
  exactText,
  exactValue,
  hidden,
  matchText,
  not,
  visible
}
import com.codeborne.selenide.ScrollIntoViewOptions
import com.codeborne.selenide.ScrollIntoViewOptions.Block
import com.codeborne.selenide.Selenide.{$, open}
import com.codeborne.selenide.Selectors.byTagAndText
import com.codeborne.selenide.SelenideElement
import com.tle.webtests.framework.PageContext
import com.tle.webtests.pageobject.AbstractPage
import io.github.openequella.Locators.byAriaLabel
import io.github.openequella.pages.components.{SelectCustomRolesDialog, SelectRolesDialog}
import org.openqa.selenium.{By, WebElement}

/** The New UI OIDC configuration page.
  *
  * Every locator here is an accessible name or role, which is also how the page is read by anyone
  * using a screen reader - so a locator breaking is a signal worth having, in a way that a broken
  * MUI class name is not.
  */
class OidcSettingsPage(context: PageContext) extends AbstractPage[OidcSettingsPage](context) {
  private val generalDetailsHeading = "General Details"
  private val savedMessage          = "Saved successfully."
  private val enableLabel           = "Enable"
  private val seamlessSsoLabel      = "Enable Seamless SSO"
  private val selectIdpLabel        = "Select Identity Provider"
  private val saveLabel             = "Save"
  private val defaultRolesSetting   = "Default roles"
  private val customRolesSetting    = "Custom roles"

  loadedBy = byTagAndText("h2", generalDetailsHeading)

  private val spinnerBy: By    = By.cssSelector("[role='progressbar']")
  private val checkboxBy: By   = By.cssSelector("input[type='checkbox']")
  private val roleDialogBy: By = By.cssSelector("[role='dialog']")
  private val optionMenuBy: By = By.cssSelector("ul[role='listbox']")
  private val idpSelectBy: By  = byAriaLabel(selectIdpLabel)
  private val snackBarBy: By   = By.id("client-snackbar")

  override def findLoadedElement: WebElement = {
    waitForSettingsToLoad()
    $(loadedBy).toWebElement
  }

  override def loadUrl(): Unit = open(context.getBaseUrl + "page/oidc")

  /** Blocks until the form is showing the configuration the server holds, rather than the empty
    * defaults it starts out with.
    *
    * The order of these two waits is the whole point of them. The page deliberately renders the
    * form straight away and covers it with the loading overlay (OEQ-2356), so the heading appearing
    * says nothing about the settings having arrived. Waiting for the heading first puts us past
    * React's first commit, which is the commit that renders the overlay - so only from there does
    * the overlay being gone mean the fetch has resolved. Asking about the overlay first is
    * trivially true, because at that point nothing has rendered at all (OEQ-3048).
    */
  private def waitForSettingsToLoad(): Unit = {
    $(loadedBy).shouldBe(visible)
    $(spinnerBy).shouldBe(hidden)
  }

  /** Clicks an element that the sticky app bar would otherwise intercept.
    *
    * A click scrolls its target only just into view, which can leave it under the bar. Centring it
    * clears the bar. The click stays a native one, so a genuine interception is still raised and
    * names the element in the way.
    */
  private def clickClearOfAppBar(element: SelenideElement): Unit =
    element
      .shouldBe(clickable)
      .scrollIntoView(ScrollIntoViewOptions.instant().block(Block.center))
      .click()

  private def switchWrapper(label: String) = $(byAriaLabel(label))

  /** MUI puts the accessible name on a switch's wrapper; the checkbox inside it holds the state. */
  private def switchInput(label: String) = switchWrapper(label).$(checkboxBy)

  /** Flips a switch, if it is not already where the caller wants it, and waits for the re-render.
    *
    * The click goes to the wrapper rather than the checkbox: the checkbox is a transparent overlay,
    * and the wrapper is both what a user hits and what carries MUI's click handling.
    */
  private def setSwitch(label: String, on: Boolean): Unit =
    if (switchInput(label).isSelected != on) {
      switchWrapper(label).click()
      switchInput(label).shouldHave(if (on) checked else not(checked))
    }

  /** Whether OIDC is enabled.
    *
    * `isSelected` waits for the switch, where `is(checked)` would answer immediately and report a
    * page that has not finished rendering as switched off - the failure this page object exists to
    * rule out.
    */
  def isOidcEnabled: Boolean = switchInput(enableLabel).isSelected

  /** Click the switch button to enable or disable OIDC. */
  def enableOidc(enable: Boolean): Unit = setSwitch(enableLabel, enable)

  def enableSeamlessSso(): Unit = setSwitch(seamlessSsoLabel, on = true)

  def disableSeamlessSso(): Unit = setSwitch(seamlessSsoLabel, on = false)

  private def textInput(label: String) = $(byAriaLabel(label)).$("input")

  /** Input text filed type of OIDC setting.
    *
    * Typing in any field re-renders the form, so the value is read back: a keystroke lost to
    * reconciliation fails here, at the field that lost it, rather than several assertions later.
    *
    * @param label
    *   the accessible name of the setting.
    * @param value
    *   the value of the setting.
    */
  def inputTextField(label: String, value: String): Unit = {
    val input = textInput(label).shouldBe(clickable)
    clearText(input)
    input.sendKeys(value)
    input.shouldHave(exactValue(value))
  }

  /** Get the value of the text field.
    *
    * @param label
    *   the accessible name of the text field.
    */
  def getTextFieldValue(label: String): String = textInput(label).getValue

  /** Select the identity provider.
    *
    * Waits out the option menu, whose backdrop takes any click aimed at the fields beneath it, and
    * then for the new platform to be showing - choosing one swaps the API detail fields over.
    */
  def selectIdP(idp: String): Unit = {
    selectOption(idpSelectBy, idp)
    $(optionMenuBy).shouldBe(hidden)
    $(idpSelectBy).shouldHave(exactText(idp))
  }

  /** Get the value of the identity provider.
    */
  def getIdpValue: String = $(idpSelectBy).getText

  private def editButtonLabel(setting: String) = s"Edit $setting"

  private def openRoleDialog(setting: String): Unit = {
    clickClearOfAppBar($(byAriaLabel(editButtonLabel(setting))))
    $(roleDialogBy).shouldBe(visible)
  }

  def openDefaultRoleDialog(): Unit = openRoleDialog(defaultRolesSetting)

  def openCustomRoleDialog(): Unit = openRoleDialog(customRolesSetting)

  /** Confirms a role dialog and waits for it to go away.
    *
    * `SelectRolesDialog.ok` returns as soon as it has clicked OK. Until the dialog has gone its
    * backdrop covers both the edit buttons and Save, and the selection reaches the page as the
    * dialog closes - so a count read before then can still be the one from before it was opened.
    */
  private def confirmRoleDialog(dialog: SelectRolesDialog): Unit = {
    dialog.ok()
    $(roleDialogBy).shouldBe(hidden)
  }

  /** Open the select roles dialog and select the roles.
    *
    * @param roles
    *   the names of the roles to select.
    */
  def selectDefaultRoles(roles: List[String]): Unit = {
    openDefaultRoleDialog()

    val roleDialog = new SelectRolesDialog(context)
    roleDialog.searchRoles(None)
    roles.foreach(roleDialog.selectRole)
    confirmRoleDialog(roleDialog)
  }

  /** The count shown beside a role setting.
    *
    * Waits for a number so that an empty or not-yet-rendered badge fails rather than being taken
    * for a count. A count of zero cannot be read this way, as MUI hides a zero badge.
    */
  private def roleCount(setting: String): Int =
    $(byAriaLabel(s"$setting selected"))
      .shouldHave(matchText("\\d+"))
      .getText
      .trim
      .toInt

  /** Get the number of selected default roles.
    */
  def getDefaultRolesNumber: Int = roleCount(defaultRolesSetting)

  /** Get the number of selected custom roles.
    */
  def getCustomRolesNumber: Int = roleCount(customRolesSetting)

  /** Open the select custom roles dialog and select the roles.
    *
    * @param roles
    *   the custom roles and oeq roles to select.
    */
  def selectCustomRoles(roles: Map[String, List[String]]): Unit = {
    openCustomRoleDialog()

    val customRoleDialog = new SelectCustomRolesDialog(context)

    customRoleDialog.searchRoles(None)
    roles.foreach { case (customRole, oeqRoles) =>
      customRoleDialog.inputCustomRole(customRole)
      oeqRoles.foreach(oeqRole => customRoleDialog.selectRole(oeqRole))
    }

    confirmRoleDialog(customRoleDialog)
  }

  def deleteCustomRoles(roles: Map[String, List[String]]): Unit = {
    openCustomRoleDialog()

    val customRoleDialog = new SelectCustomRolesDialog(context)
    roles.foreach({ case (customRole, oeqRoles) =>
      oeqRoles.foreach(oeqRole => customRoleDialog.deleteRole(customRole, oeqRole))
    })

    confirmRoleDialog(customRoleDialog)
  }

  /** Click the save button to save the OIDC settings.
    *
    * Any previous message is waited out first, since one stays up for several seconds and would
    * satisfy the wait below without this save having been confirmed. Save is also disabled until
    * there is something to save, and clicking a disabled button does nothing whatsoever - which
    * looks exactly like a click that worked, until the wait times out.
    *
    * Waiting for the message is not cosmetic: it only appears once the request has come back and
    * the page has taken the saved values as its new baseline. Before that the page still considers
    * itself dirty, and its navigation guard would turn the next load into a browser dialog.
    */
  def save(): Unit = {
    $(snackBarBy).shouldBe(hidden)
    clickClearOfAppBar($(byAriaLabel(saveLabel)))
    $(snackBarBy).shouldHave(exactText(savedMessage))
  }
}
