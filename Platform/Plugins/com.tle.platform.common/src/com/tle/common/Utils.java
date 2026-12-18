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

package com.tle.common;

import java.util.concurrent.TimeUnit;

/**
 * String helpers whose exact output other code relies on: the HTML, XML and JavaScript escaping
 * used by the Sections framework and by XML exports, plus lenient parsing and duration formatting.
 *
 * <p>For anything else, use the JDK, commons-lang3 or commons-text, as described in AGENTS.md.
 */
public final class Utils {

  private Utils() {
    throw new UnsupportedOperationException();
  }

  /** The name of the character encoding used for text throughout the platform. */
  public static final String CHARSET_ENCODING = "UTF-8";

  /**
   * Escapes text for an HTML or XML attribute value or element body, keeping the result ASCII-only
   * so that it survives any output encoding.
   *
   * <ul>
   *   <li>{@code <}, {@code >}, {@code &} and {@code "} become entity references; {@code '} is left
   *       as it is.
   *   <li>Every other character above U+007F becomes a hexadecimal character reference.
   *   <li>Characters that XML 1.0 forbids are dropped: control characters other than tab, line feed
   *       and carriage return; U+FFFE and U+FFFF; and surrogates, so characters outside the Basic
   *       Multilingual Plane, such as emoji, are lost.
   * </ul>
   *
   * @return the escaped text, or {@code ""} if {@code szStr} is null, empty or only whitespace
   * @see #unent(String)
   */
  public static String ent(String szStr) {
    if (Check.isEmpty(szStr)) {
      return "";
    }

    StringBuilder szOut = new StringBuilder();
    final char[] chars = szStr.toCharArray();
    for (final char ch : chars) {
      switch (ch) {
        case '<':
          szOut.append("&lt;");
          break;

        case '>':
          szOut.append("&gt;");
          break;

        case '&':
          szOut.append("&amp;");
          break;

        case '"':
          szOut.append("&quot;");
          break;

        default:
          // http://www.w3.org/TR/2000/REC-xml-20001006#NT-Char
          // regular displayable ASCII:
          if (ch == 0xA || ch == 0xD || ch == 0x9 || (ch >= 0x20 && ch <= 0x007F)) {
            szOut.append(ch);
          } else if ((ch > 0x007F && ch <= 0xD7FF)
              || (ch >= 0xE000 && ch <= 0xFFFD)
              || (ch >= 0x10000 && ch <= 0x10FFFF)) {
            szOut.append("&#x");
            final String hexed = Integer.toHexString(ch);
            // wooo, unrolled loops
            switch (4 - hexed.length()) {
              case 3:
              case 2:
              case 1:
                szOut.append('0');
                break;
              default:
                break;
            }
            szOut.append(hexed);
            szOut.append(';');
          }
          // else we discard the character entirely.
          // It CANNOT be placed in XML
          break;
      }
    }

    return szOut.toString();
  }

  /**
   * Decodes the entity references found in HTML text: the named references {@code &nbsp;}, {@code
   * &quot;}, {@code &apos;}, {@code &lt;}, {@code &gt;} and {@code &amp;}, in any case, and decimal
   * character references such as {@code &#233;}. Other named references are left as they are.
   *
   * <p>This is not the inverse of {@link #ent(String)}: hexadecimal character references, which
   * {@code ent} produces for non-ASCII characters, are not understood and are dropped from the
   * result.
   *
   * @param szStr the text to decode; must not be null
   * @return the decoded text
   */
  public static String unent(String szStr) {
    StringBuilder out = new StringBuilder();
    StringBuilder ent = new StringBuilder();
    boolean inEnt = false;
    int len = szStr.length();
    for (int offs = 0; offs < len; offs++) {
      char c = szStr.charAt(offs);
      if (inEnt) {
        if ((c == '#' || Character.isLetterOrDigit(c)) && ent.length() <= 6) {
          ent.append(c);
          continue;
        }
        if (c == ';') {
          inEnt = false;
          String szEnt = ent.toString().toLowerCase();
          if (szEnt.equals("nbsp")) {
            out.append('\240');
            continue;
          }
          if (szEnt.equals("quot")) {
            out.append('"');
            continue;
          }
          if (szEnt.equals("apos")) {
            out.append('\'');
            continue;
          }
          if (szEnt.equals("lt")) {
            out.append('<');
            continue;
          }
          if (szEnt.equals("gt")) {
            out.append('>');
            continue;
          }
          if (szEnt.equals("amp")) {
            out.append('&');
            continue;
          }
          if (szEnt.length() > 0 && szEnt.charAt(0) == '#') {
            try {
              out.append((char) Integer.parseInt(szEnt.substring(1)));
            } catch (NumberFormatException e) {
              // Ignore
            }
          } else {
            out.append('&');
            out.append(ent);
            out.append(c);
          }
        } else {
          inEnt = false;
          out.append('&');
          out.append(ent);
          offs--;
        }
        continue;
      }
      if (c == '&') {
        inEnt = true;
        ent.setLength(0);
      } else {
        out.append(c);
      }
    }

    if (inEnt) {
      out.append('&');
      out.append(ent);
    }
    return out.toString();
  }

  /**
   * Parses a boolean leniently, ignoring case: {@code true}, {@code 1}, {@code yes}, {@code on} and
   * {@code t} are true; {@code false}, {@code 0}, {@code no}, {@code off} and {@code f} are false.
   * Surrounding whitespace is not ignored, so {@code " yes"} gives the default.
   *
   * @return the parsed value, or {@code defaultValue} for null, blank or anything else
   */
  public static boolean parseLooseBool(String s, boolean defaultValue) {
    if (s == null || s.trim().length() == 0) {
      return defaultValue;
    }
    if (Boolean.TRUE.toString().equalsIgnoreCase(s)
        || "1".equalsIgnoreCase(s)
        || "yes".equalsIgnoreCase(s)
        || "on".equalsIgnoreCase(s)
        || "t".equalsIgnoreCase(s)) {
      return true;
    } else if (Boolean.FALSE.toString().equalsIgnoreCase(s)
        || "0".equalsIgnoreCase(s)
        || "no".equalsIgnoreCase(s)
        || "off".equalsIgnoreCase(s)
        || "f".equalsIgnoreCase(s)) {
      return false;
    } else {
      return defaultValue;
    }
  }

  /**
   * Parses a decimal integer, falling back to a default rather than throwing. Surrounding
   * whitespace is not ignored, so {@code " 1"} gives the default.
   *
   * @return the parsed value, or {@code defaultInt} if {@code s} is null, blank or not an integer
   */
  public static int parseInt(String s, int defaultInt) {
    if (Check.isEmpty(s)) {
      return defaultInt;
    }
    try {
      return Integer.parseInt(s);
    } catch (NumberFormatException e) {
      return defaultInt;
    }
  }

  private static void addHexValue(StringBuilder sbuf, int num) {
    String hex = Integer.toHexString(num);
    for (int len = hex.length(); len < 4; len++) {
      sbuf.append('0');
    }
    sbuf.append(hex);
  }

  /**
   * Escapes text for the inside of a JavaScript string literal quoted with either {@code '} or
   * {@code "}. Backslashes are doubled, and both quote characters and every control character below
   * U+0020 become <code>&#92;uXXXX</code> escapes. {@code <} and {@code /} are not escaped, so the
   * result alone is not safe inside an inline {@code <script>} element.
   *
   * @return the escaped text, or {@code ""} if {@code szStr} is null
   */
  public static String jsescape(String szStr) {
    StringBuilder szOut = new StringBuilder();

    if (szStr != null) {
      final int count = szStr.length();
      for (int i = 0; i < count; i++) {
        char ch = szStr.charAt(i);
        if (ch < 0x20) {
          szOut.append("\\u");
          addHexValue(szOut, ch);
        } else {
          switch (ch) {
            case '\\':
              szOut.append("\\\\");
              break;
            case '\'':
            case '"':
              szOut.append("\\u");
              addHexValue(szOut, ch);
              break;
            default:
              szOut.append(ch);
          }
        }
      }
    }
    return szOut.toString();
  }

  /**
   * Formats a duration for display: under a minute as a plain number of seconds, such as {@code
   * 45}, otherwise as {@code HH:MM:SS}, with hours not wrapping at a day.
   *
   * @param duration the duration in seconds
   */
  public static String formatDuration(long duration) {
    if (duration < TimeUnit.MINUTES.toSeconds(1)) {
      return Long.toString(duration);
    }
    // TimeUnits truncates extra seconds, aka, floor()
    long hours = TimeUnit.SECONDS.toHours(duration);
    long minutes = TimeUnit.SECONDS.toMinutes(duration) - TimeUnit.HOURS.toMinutes(hours);
    long seconds = duration - TimeUnit.HOURS.toSeconds(hours) - TimeUnit.MINUTES.toSeconds(minutes);

    return String.format("%02d:%02d:%02d", hours, minutes, seconds);
  }
}
