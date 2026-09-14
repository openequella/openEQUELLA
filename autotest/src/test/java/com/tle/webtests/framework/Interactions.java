package com.tle.webtests.framework;

import static com.codeborne.selenide.ScrollIntoViewOptions.Block.center;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$x;

import com.codeborne.selenide.ScrollIntoViewOptions;
import com.codeborne.selenide.SelenideElement;
import org.openqa.selenium.By;

/** Element interactions shared by page objects across all three hierarchies. */
public final class Interactions {
  private Interactions() {
    throw new AssertionError("Not instantiable");
  }

  /**
   * Scrolls the element to the middle of the viewport and clicks it.
   *
   * <p>A click scrolls an element only just far enough to be in view, which can leave it beneath
   * something anchored to the edge of the window - the New UI's app bar, for instance, whose Tasks
   * icon then receives the click instead. That looks exactly like a click that worked, right up
   * until the wait for whatever it should have triggered times out. Centring the element first
   * clears anything fixed to the top or bottom.
   *
   * <p>The click stays a native one rather than an Actions click, so a genuine interception is
   * still raised and names the element in the way instead of being silently swallowed. No explicit
   * clickable check is needed either: Selenide's own click asserts that and retries until the
   * standard timeout.
   */
  public static void scrollToCentreAndClick(SelenideElement element) {
    element.scrollIntoView(ScrollIntoViewOptions.instant().block(center)).click();
  }

  /** Locates the element and clicks it, as {@link #scrollToCentreAndClick(SelenideElement)}. */
  public static void scrollToCentreAndClick(By locator) {
    scrollToCentreAndClick($(locator));
  }

  /**
   * Locates the element by XPath and clicks it, as {@link
   * #scrollToCentreAndClick(SelenideElement)}.
   *
   * <p>Named for Selenide's {@code $x} rather than overloading on {@code String}, because a bare
   * String overload beside {@code $}, where a String means a CSS selector, would eventually be
   * handed one.
   */
  public static void scrollToCentreAndClickX(String xpath) {
    scrollToCentreAndClick($x(xpath));
  }
}
