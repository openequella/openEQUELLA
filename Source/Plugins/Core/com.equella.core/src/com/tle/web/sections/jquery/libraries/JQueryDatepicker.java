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
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@NonNullByDefault
public class JQueryDatepicker implements JavascriptModule {
  private static final long serialVersionUID = 1L;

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

  @Nullable
  public static PreRenderable getLangPackInclude(Locale locale) {
    // lang include
    String langPack = findLangPack(locale);
    if (langPack != null) {
      return new IncludeFile(
          urlHelper.url("vendor/jquery-ui/ui/i18n/datepicker-" + langPack + ".js"), PRERENDER);
    }
    return null;
  }

  private static final Set<String> LANG_PACKS = new HashSet<String>();

  static {
    // Mirrors node_modules/jquery-ui/ui/i18n/datepicker-*.js (jQuery UI 1.13.3); keep in sync on
    // upgrade.
    // TODO OEQ-3127: derive this list from those files so upgrades need no manual sync.
    final String[] packs =
        new String[] {
          "af", "ar-DZ", "ar", "az", "be", "bg", "bs", "ca", "cs", "cy-GB", "da", "de-AT", "de",
          "el", "en-AU", "en-GB", "en-NZ", "eo", "es", "et", "eu", "fa", "fi", "fo", "fr-CA",
          "fr-CH", "fr", "gl", "he", "hi", "hr", "hu", "hy", "id", "is", "it-CH", "it", "ja", "ka",
          "kk", "km", "ko", "ky", "lb", "lt", "lv", "mk", "ml", "ms", "nb", "nl-BE", "nl", "nn",
          "no", "pl", "pt-BR", "pt", "rm", "ro", "ru", "sk", "sl", "sq", "sr-SR", "sr", "sv", "ta",
          "th", "tj", "tr", "uk", "vi", "zh-CN", "zh-HK", "zh-TW"
        };
    for (String pack : packs) {
      LANG_PACKS.add(pack);
    }
  }

  @Nullable
  private static String findLangPack(Locale locale) {
    final String lang = locale.getLanguage();
    String country = locale.getCountry();
    if (country != null) {
      country = country.toUpperCase();
    }
    final String composite = lang + '-' + country;
    // en-US is the default for datepicker, there is no pack for this
    if (composite.equals("en-US")) {
      return null;
    }

    if (LANG_PACKS.contains(composite)) {
      return composite;
    }
    if (LANG_PACKS.contains(lang)) {
      return lang;
    }
    // look for same lang with a different country
    for (String pack : LANG_PACKS) {
      if (pack.startsWith(lang + '-')) {
        return pack;
      }
    }

    return null;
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
