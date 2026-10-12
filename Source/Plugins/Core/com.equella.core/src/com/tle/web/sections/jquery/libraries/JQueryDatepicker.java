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

package com.tle.web.sections.jquery.libraries;

import com.tle.annotation.NonNullByDefault;
import com.tle.annotation.Nullable;
import com.tle.common.i18n.CurrentLocale;
import com.tle.core.javascript.JavascriptModule;
import com.tle.web.resources.PluginResourceHelper;
import com.tle.web.resources.ResourcesService;
import com.tle.web.sections.jquery.JQuerySelector;
import com.tle.web.sections.js.JSCallable;
import com.tle.web.sections.js.JSExpression;
import com.tle.web.sections.js.JSStatements;
import com.tle.web.sections.js.generic.Js;
import com.tle.web.sections.js.generic.function.ExternallyDefinedFunction;
import com.tle.web.sections.js.generic.function.IncludeFile;
import com.tle.web.sections.render.PreRenderable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NonNullByDefault
public class JQueryDatepicker implements JavascriptModule {
  private static final long serialVersionUID = 1L;

  private static final Logger LOGGER = LoggerFactory.getLogger(JQueryDatepicker.class);

  // Written by the core build from the jQuery UI package, one locale code per line.
  private static final String LANG_PACK_LIST = "web/vendor/jquery-ui/ui/i18n/datepicker-langs.txt";

  // The URL path of one language pack, filled in with its locale code (e.g. de-AT).
  private static final String LANG_PACK_PATH = "vendor/jquery-ui/ui/i18n/datepicker-%s.js";

  private static final List<String> LANG_PACKS = loadLangPacks();

  private static final PluginResourceHelper urlHelper =
      ResourcesService.getResourceHelper(JQueryDatepicker.class);

  public static final PreRenderable PRERENDER =
      new IncludeFile(urlHelper.url("js/datepicker.js"), JQueryUICore.PRERENDER);

  private static final JSCallable SETUP_PICKER_FUNCTION =
      new ExternallyDefinedFunction("setupPicker", PRERENDER);

  public static final JSCallable DISABLE_PICKER_FUNCTION =
      new ExternallyDefinedFunction("disablePicker", PRERENDER);

  private static final String IMAGE_URL = urlHelper.url("images/calendar-icon.png");

  public static JSStatements setupPicker(
      JQuerySelector visibleElement,
      JQuerySelector invisibleElement,
      Integer timezoneOffset,
      JSExpression onChangeExpression,
      JQuerySelector secondDateInvisibleElement,
      boolean primary,
      String pickerFormat,
      Long initialDate,
      String buttonText) {
    return Js.call_s(
        SETUP_PICKER_FUNCTION,
        visibleElement,
        invisibleElement,
        timezoneOffset,
        onChangeExpression,
        secondDateInvisibleElement,
        primary,
        pickerFormat,
        initialDate,
        IMAGE_URL,
        buttonText);
  }

  /**
   * Returns a script include for the best available locale, or {@code null} when using datepicker's
   * built-in US English settings or when no matching language pack exists.
   */
  @Nullable
  public static PreRenderable getLangPackInclude(Locale locale) {
    return findLangPack(locale).map(JQueryDatepicker::createLangPackInclude).orElse(null);
  }

  /**
   * Reads the language packs listed in {@link #LANG_PACK_LIST}. Never throws: if the list is
   * missing or unreadable it logs a warning and returns no packs, so datepickers use US English.
   */
  private static List<String> loadLangPacks() {
    try (InputStream in =
        JQueryDatepicker.class.getClassLoader().getResourceAsStream(LANG_PACK_LIST)) {
      if (in == null) {
        LOGGER.warn("No datepicker language pack list at {}; using US English", LANG_PACK_LIST);
        return List.of();
      }
      return parseLangPacks(in);
    } catch (IOException e) {
      LOGGER.warn("Unable to read datepicker language pack list {}", LANG_PACK_LIST, e);
      return List.of();
    }
  }

  /**
   * Parses the list, one locale code per line. The codes are sorted so the fallback to another
   * country is always the same.
   */
  private static List<String> parseLangPacks(InputStream in) throws IOException {
    return new String(in.readAllBytes(), StandardCharsets.UTF_8)
        .lines()
        .map(String::strip)
        .filter(line -> !line.isEmpty())
        .sorted()
        .toList();
  }

  /**
   * Finds the language pack for a locale: first for its language and country, otherwise for its
   * language alone, or for its language with any other country.
   */
  private static Optional<String> findLangPack(Locale locale) {
    String language = locale.getLanguage();
    String languageAndCountry = language + "-" + locale.getCountry();

    // US English is built into datepicker.
    if (language.isEmpty() || "en-US".equals(languageAndCountry)) {
      return Optional.empty();
    }

    return findPackForCountryOrLanguage(languageAndCountry, language)
        .or(() -> findPackForAnyCountry(language));
  }

  /**
   * The pack for the language and country (e.g. de-AT), or else for the language alone (e.g. de).
   */
  private static Optional<String> findPackForCountryOrLanguage(
      String languageAndCountry, String language) {
    return Stream.of(languageAndCountry, language).filter(LANG_PACKS::contains).findFirst();
  }

  /** The first pack, in sorted order, for the language with any country (e.g. en-AU for en). */
  private static Optional<String> findPackForAnyCountry(String language) {
    return LANG_PACKS.stream().filter(pack -> pack.startsWith(language + "-")).findFirst();
  }

  private static IncludeFile createLangPackInclude(String pack) {
    return new IncludeFile(urlHelper.url(String.format(LANG_PACK_PATH, pack)), PRERENDER);
  }

  @Override
  public String getDisplayName() {
    return CurrentLocale.get("com.tle.web.sections.jquery.modules.datepicker.name");
  }

  @Override
  public String getId() {
    return "datepicker";
  }

  @Override
  public Object getPreRenderer() {
    return PRERENDER;
  }
}
