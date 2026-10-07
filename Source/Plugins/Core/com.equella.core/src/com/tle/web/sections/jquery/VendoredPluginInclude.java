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

package com.tle.web.sections.jquery;

import com.tle.web.resources.PluginResourceHelper;
import com.tle.web.resources.ResourcesService;
import com.tle.web.sections.jquery.libraries.JQueryCore;
import com.tle.web.sections.js.generic.function.IncludeFile;
import com.tle.web.sections.render.CssInclude;
import com.tle.web.sections.render.PreRenderable;

/**
 * Includes a third-party jQuery plugin that is vendored as source in the jquery subproject's
 * vendor/ directory and served from web/vendor/ (see jquery/README.md). Paths are relative to
 * vendor/, and jQuery core is always loaded first. Libraries installed from npm are not vendored;
 * include those with a plain IncludeFile.
 */
public class VendoredPluginInclude extends IncludeFile {
  private static final PluginResourceHelper urlHelper =
      ResourcesService.getResourceHelper(VendoredPluginInclude.class);

  public VendoredPluginInclude(String path, PreRenderable... dependencies) {
    super(url(path), dependencies);
    addPreRenderer(JQueryCore.PRERENDER);
  }

  /** The URL of a vendored plugin file, e.g. {@code url("fancybox/jquery.fancybox.css")}. */
  public static String url(String path) {
    return urlHelper.url("vendor/" + path);
  }

  /** Starts a stylesheet include for a vendored plugin file. */
  public static CssInclude.CssIncludeBuilder css(String path) {
    return CssInclude.include(url(path));
  }
}
