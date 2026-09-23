package com.tle.webtests.pageobject.wizard.controls;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

import com.codeborne.selenide.SelenideElement;
import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.wizard.AbstractWizardControlPage;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

public abstract class AbstractWizardControl<T extends AbstractWizardControl<T>>
    extends NewAbstractWizardControl<T> {
  private By invalidMessageBy() {
    return wizIdXPath("//div/p[@class='ctrlinvalidmessage']");
  }

  public AbstractWizardControl(
      PageContext context, int ctrlnum, AbstractWizardControlPage<?> page) {
    super(context, ctrlnum, page);
  }

  @Override
  protected abstract WebElement findLoadedElement();

  /**
   * Answers immediately, and answers false when the message is absent as well as when it is hidden.
   *
   * <p>Callers use this to branch, so it must not wait out the standard timeout to say "no". The
   * previous form asked a freshly located element whether it was displayed, which threw rather than
   * returning false when the control had not rendered the message at all.
   */
  public boolean isShowingAnyError() {
    return $(invalidMessageBy()).is(visible);
  }

  public String getInvalidMessage() {
    SelenideElement message = $(invalidMessageBy());
    return message.is(visible) ? message.getText() : "";
  }
}
