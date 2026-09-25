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

import com.tle.web.sections.SectionUtils;
import com.tle.web.sections.events.PreRenderContext;
import com.tle.web.sections.events.RenderContext;
import com.tle.web.sections.jquery.libraries.JQueryCore;
import com.tle.web.sections.js.ElementId;
import com.tle.web.sections.js.JSCallable;
import com.tle.web.sections.js.JSExpression;
import com.tle.web.sections.js.JSUtils;
import com.tle.web.sections.js.generic.Js;
import com.tle.web.sections.js.generic.expression.AbstractExpression;
import com.tle.web.sections.js.generic.expression.ArrayExpression;
import com.tle.web.sections.js.generic.expression.CombinedExpression;
import com.tle.web.sections.js.generic.expression.CombinedPropertyExpression;
import com.tle.web.sections.js.generic.expression.FunctionCallExpression;
import com.tle.web.sections.js.generic.expression.PropertyExpression;
import com.tle.web.sections.js.generic.expression.ScriptExpression;
import com.tle.web.sections.js.generic.expression.StringExpression;
import com.tle.web.sections.js.generic.function.ExternallyDefinedFunction;
import java.util.Optional;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;

public class JQuerySelector extends AbstractExpression {
  /** Ids jQuery resolves via its getElementById fast path; emitted as plain literals. */
  private static final Pattern PLAIN_ID = Pattern.compile("[A-Za-z0-9_-]+");

  /** jQuery's CSS escaper, used at runtime for ids that {@link #PLAIN_ID} does not match. */
  private static final JSCallable ESCAPE_SELECTOR =
      new ExternallyDefinedFunction("$.escapeSelector", 1, JQueryCore.PRERENDER);

  private ElementId elementId;
  private JSExpression expr;
  private JSExpression contextExpr;

  /** Selector kinds: an element id, a class name, a raw selector, or a name attribute. */
  public enum Type {
    ID,
    CLASS,
    RAW,
    NAME
  }

  /** Builds the selector string for every type except {@link Type#ID}. */
  private String getSelectString(Type type, String id) {
    String escapedId = JSUtils.escape(id, false);
    return switch (type) {
      case CLASS -> "." + escapedId;
      case RAW -> escapedId;
      case NAME -> "[name=\"" + escapedId + "\"]";
      case ID -> throw new IllegalArgumentException("ID selectors are built by selectorArgument");
    };
  }

  public JQuerySelector(Object expr) {
    this.expr = JSUtils.convertExpression(expr);
  }

  public JQuerySelector(ElementId id) {
    this.elementId = id;
    id.registerUse();
  }

  public JQuerySelector(Type type, String id) {
    this.expr = selectorArgument(type, id);
  }

  public void setContextExpr(JSExpression contextExpr) {
    this.contextExpr = contextExpr;
  }

  @Override
  public String getExpression(RenderContext info) {
    if (expr == null) {
      expr = selectorArgument(Type.ID, elementId.getElementId(info));
    }

    return JQueryCore.JQUERY.getExpressionForCall(
        info,
        contextExpr == null ? new JSExpression[] {expr} : new JSExpression[] {expr, contextExpr});
  }

  @Override
  public void preRender(PreRenderContext info) {
    SectionUtils.preRender(info, JQueryCore.JQUERY, expr, contextExpr);
  }

  public static JSExpression valueSetExpression(ElementId element, Object value) {
    return new CombinedPropertyExpression(
        new JQuerySelector(element),
        new PropertyExpression(new FunctionCallExpression("val", value)));
  }

  public static JSExpression valueGetExpression(ElementId element) {
    return new CombinedPropertyExpression(
        new JQuerySelector(element), new PropertyExpression(new FunctionCallExpression("val")));
  }

  public static JSExpression methodCallExpression(
      ElementId element, JSCallable method, Object... params) {
    return methodCallExpression(new JQuerySelector(element), method, params);
  }

  public static JSExpression methodCallExpression(
      Type type, String id, JSCallable method, Object... params) {
    return methodCallExpression(new JQuerySelector(type, id), method, params);
  }

  private static JSExpression methodCallExpression(
      JQuerySelector selector, JSCallable method, Object... params) {
    return new CombinedPropertyExpression(
        selector, new PropertyExpression(Js.call(method, params)));
  }

  /**
   * Builds the argument for {@code $()}. A blank id gives an empty set instead of {@code $('#')}.
   */
  private JSExpression selectorArgument(Type type, String id) {
    if (type != Type.ID) {
      return new StringExpression(getSelectString(type, id));
    }
    return Optional.ofNullable(id)
        .filter(StringUtils::isNotBlank)
        .map(this::idSelectorArgument)
        .orElseGet(ArrayExpression::new);
  }

  /**
   * Builds an {@code #id} selector. Ids made of letters, digits, {@code _} and {@code -} are used
   * as they are; any other id is escaped in the browser by {@code $.escapeSelector}.
   */
  private JSExpression idSelectorArgument(String id) {
    if (PLAIN_ID.matcher(id).matches()) {
      return new StringExpression("#" + id);
    }
    // Rarely reached: generated ids are almost always plain.
    return new CombinedExpression(
        new ScriptExpression("'#'+"),
        new FunctionCallExpression(ESCAPE_SELECTOR, new StringExpression(id)));
  }
}
