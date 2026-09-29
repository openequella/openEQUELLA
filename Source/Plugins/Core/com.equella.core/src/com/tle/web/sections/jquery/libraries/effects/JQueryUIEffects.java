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

package com.tle.web.sections.jquery.libraries.effects;

import com.tle.annotation.Nullable;
import com.tle.common.i18n.CurrentLocale;
import com.tle.core.javascript.JavascriptModule;
import com.tle.web.sections.jquery.libraries.JQueryUICore;
import com.tle.web.sections.render.PreRenderable;
import java.util.Set;

/**
 * Advanced Scripting module {@code jquery.ui-effects-core}, and the lookup for effects named at
 * runtime (e.g. an AJAX update's {@code showEffect}). Every effect ships in the jQuery UI bundle,
 * so code that needs one depends on {@link JQueryUICore#PRERENDER} directly.
 */
public class JQueryUIEffects implements JavascriptModule {
  private static final long serialVersionUID = 1L;

  /** The effects available in jQuery UI effect. */
  private static final Set<String> AVAILABLE_EFFECT_NAMES =
      Set.of(
          "blind",
          "bounce",
          "clip",
          "drop",
          "explode",
          "fade",
          "fold",
          "highlight",
          "pulsate",
          "scale",
          "shake",
          "slide",
          "transfer");

  /**
   * Resolves an effect named at runtime, e.g. a {@code showEffect} parameter on an AJAX update.
   *
   * @param effect a jQuery UI effect name, such as {@code "blind"} or {@code "highlight"}
   * @return {@link JQueryUICore#PRERENDER}, since every effect ships in the jQuery UI bundle, or
   *     {@code null} if {@code effect} is not a jQuery UI effect
   */
  @Nullable
  public static PreRenderable getEffectLibrary(String effect) {
    return AVAILABLE_EFFECT_NAMES.contains(effect) ? JQueryUICore.PRERENDER : null;
  }

  @Override
  public String getDisplayName() {
    return CurrentLocale.get("com.tle.web.sections.jquery.modules.effects.core");
  }

  @Override
  public String getId() {
    return "ui-effects-core";
  }

  @Override
  public Object getPreRenderer() {
    return JQueryUICore.PRERENDER;
  }
}
