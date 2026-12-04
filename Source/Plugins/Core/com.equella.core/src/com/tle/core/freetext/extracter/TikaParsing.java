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

package com.tle.core.freetext.extracter;

import java.io.IOException;
import java.io.InputStream;
import org.apache.tika.detect.DefaultDetector;
import org.apache.tika.exception.TikaException;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.DefaultParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.xml.sax.ContentHandler;
import org.xml.sax.SAXException;

/**
 * Parses documents with Apache Tika, detecting each document's type automatically.
 *
 * <p>Tika discovers its detectors and parsers through service lookups, which by default use the
 * thread context classloader. Inside a JPF plugin that is not reliably the plugin's own, so
 * discovery is pinned to the classloader that loaded this class. The parser is thread-safe and
 * built once.
 */
public final class TikaParsing {
  private static final ClassLoader LOADER = TikaParsing.class.getClassLoader();
  private static final Parser PARSER =
      new AutoDetectParser(new DefaultDetector(LOADER), new DefaultParser(LOADER));

  private TikaParsing() {}

  /**
   * Parses {@code input}, streaming its content to {@code handler} and collecting what Tika learns
   * about it into {@code metadata}. {@code input} is closed once parsing finishes, which also
   * releases any temporary files Tika spooled it to.
   */
  public static void parse(InputStream input, ContentHandler handler, Metadata metadata)
      throws IOException, SAXException, TikaException {
    try (TikaInputStream tikaInput = TikaInputStream.get(input)) {
      PARSER.parse(tikaInput, handler, metadata, new ParseContext());
    }
  }
}
