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

package com.dytech.edge.common;

import com.tle.common.Check;
import java.io.IOException;
import java.io.InputStream;
import java.text.MessageFormat;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Properties;
import java.util.Random;

@SuppressWarnings("nls")
public final class Version {
  private static final String VERSION_PROPERTIES = "/version.properties";
  private static final String DISPLAY_KEY = "version.display";
  private static final String COMMIT_KEY = "version.commit";
  private static final String TIMESTAMP_KEY = "version.timestamp";

  private final String displayName;
  private final String semanticVersion;
  private final String commit;
  private final Instant buildTime;
  private boolean dev;

  public static Version load() {
    try (InputStream in = Version.class.getResourceAsStream(VERSION_PROPERTIES)) {
      Properties p = null;
      if (in != null) {
        p = new Properties();
        p.load(in);
      }
      return load(p);
    } catch (IOException ex) {
      throw new RuntimeException("Error attempting to load version.properties");
    }
  }

  /**
   * Builds a Version from the properties the build writes to {@code version.properties}, or a
   * development version when {@code p} is null.
   *
   * <p>The build time comes from {@code version.timestamp} (epoch seconds). A development version,
   * or a properties file where that key is missing or malformed, is treated as built now - the
   * build time only dates the copyright notice, so it must never stop a version from loading.
   */
  public static Version load(Properties p) {
    if (p == null) {
      return new Version(
          "dev" + new Random().nextInt(1000), "Development", "dev (dev)", Instant.now(), true);
    } else {
      String displayName = p.getProperty(DISPLAY_KEY);
      String semanticVersion = displayName.substring(0, displayName.indexOf("-"));
      return new Version(
          semanticVersion, displayName, p.getProperty(COMMIT_KEY), readBuildTime(p), false);
    }
  }

  private static Instant readBuildTime(Properties p) {
    return Optional.ofNullable(p.getProperty(TIMESTAMP_KEY))
        .flatMap(Version::parseEpochSeconds)
        .orElseGet(Instant::now);
  }

  private static Optional<Instant> parseEpochSeconds(String timestamp) {
    try {
      long epochSeconds = Long.parseLong(timestamp);
      Instant buildTime = Instant.ofEpochSecond(epochSeconds);
      return Optional.of(buildTime);
    } catch (NumberFormatException | DateTimeException e) {
      return Optional.empty();
    }
  }

  private Version(
      String semanticVersion, String displayName, String commit, Instant buildTime, boolean dev) {
    this.semanticVersion = semanticVersion;
    this.displayName = displayName;
    this.commit = commit;
    this.buildTime = buildTime;
    this.dev = dev;
  }

  public boolean isDevelopment() {
    return dev;
  }

  public String getCommit() {
    return commit;
  }

  public String getSemanticVersion() {
    return semanticVersion;
  }

  public String getDisplay() {
    return displayName;
  }

  /** The year, in UTC, in which this version was built. */
  public int getBuildYear() {
    return buildTime.atZone(ZoneOffset.UTC).getYear();
  }

  public String getFull() {
    return MessageFormat.format("{0} ({1})", semanticVersion, displayName);
  }

  /**
   * Both this version and the parameter are evaluated as doubles, to compare the major.minor number
   * (eg 4.2, 5.3 etc) to determine if a license is trumped by the running system (assuming
   * this.version to be the running system and the other to be the licence). If the parameter is
   * empty, we determine yes (any actual version trumps a no-show. If the parameter is non-digital
   * it trumps any running version number so we return false.
   *
   * @param otherVersion
   * @return true if this.version greater the other, otherwise false.
   */
  public boolean greaterVersionThan(String otherVersion) {
    // no actual licence value presented? This.version is greater.
    if (Check.isEmpty(otherVersion)) {
      return true;
    }

    otherVersion = otherVersion.trim();

    // Non-digit licence value? License.DEVELOPMENT_BUILD trumps
    // this.version.
    // Any other non-numeric value is deemed lower than this.version.
    if (otherVersion.startsWith("dev")) {
      return false;
    }

    // Empty or non-digit this.version? Allow anything. Either way return
    // false.
    if (Check.isEmpty(semanticVersion) || !Character.isDigit(semanticVersion.charAt(0))) {
      return false;
    }

    return getMajorMinorValue(semanticVersion) > getMajorMinorValue(otherVersion);
  }

  /**
   * A tolerant double parser, doesn't throw any exceptions or complain. Unparsable strings returned
   * as zero. Negatives not considered (hence a leading '-' renders the string unparsable.<br>
   * From a string with an arbitrary content, extract the numeric value including the decimal part
   * beyond (any) decimal point. Stop parsing once second point or non-digit found, so from
   * 5.01.Alpha6 we get a double: 5.01
   *
   * @param str
   * @return
   */
  public static double getMajorMinorValue(String str) {
    double dbl = 0;
    boolean decimalPoint = false;
    int decimalIndex = 1;
    for (int i = 0; i < str.length(); ++i) {
      if (!decimalPoint && str.charAt(i) == '.') {
        decimalPoint = true;
        continue;
      }
      if (Character.isDigit(str.charAt(i))) {
        int charDigit = Character.getNumericValue(str.charAt(i));
        if (!decimalPoint) {
          dbl = (dbl * 10) + charDigit;
        } else {
          dbl += charDigit / Math.pow(10, decimalIndex);
          decimalIndex++;
        }
      } else {
        break;
      }
    }
    return dbl;
  }
}
