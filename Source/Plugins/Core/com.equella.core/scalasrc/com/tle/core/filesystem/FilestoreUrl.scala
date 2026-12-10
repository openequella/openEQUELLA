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

package com.tle.core.filesystem

import com.tle.beans.item.ItemKey
import com.tle.common.URLUtils

/** Builds the URLs of the servlets that serve files from file stores: items', and staging areas'.
  * [[com.tle.core.filesystem.staging.StagingFileUrl]] builds on it for staging files.
  */
object FilestoreUrl {

  /** The first path segment of the servlet that serves item and staging files. */
  private[filesystem] val FILE_SERVLET = "file"

  /** The first path segment of the servlet that serves item and staging thumbnails. */
  private[filesystem] val THUMBNAIL_SERVLET = "thumbs"

  private val SEGMENT_SEPARATOR = "/"

  /** Whether `URLUtils.urlEncode` leaves a `#` unencoded, to start the URL's fragment. It must not
    * here: a `#` in a file's path is part of the file's name, so it is encoded.
    */
  private val PRESERVE_ANCHOR = false

  /** Gets the URL of a file in an item.
    *
    * @param itemId
    *   the item holding the file
    * @param path
    *   the path of the file within the item, which is encoded, keeping its folders
    * @return
    *   the URL, relative to the institution URL
    */
  def getItemFilePath(itemId: ItemKey, path: String): String =
    getPath(Seq(FILE_SERVLET, itemId.toString), path)

  /** Gets the URL a servlet serves a file at.
    *
    * @param location
    *   the URL's leading segments, which name the servlet and the file store
    * @param filePath
    *   the path of the file within the file store, which is encoded, keeping its folders
    * @return
    *   the URL, relative to the institution URL
    */
  private[filesystem] def getPath(location: Seq[String], filePath: String): String = {
    val encodedPath = URLUtils.urlEncode(filePath, PRESERVE_ANCHOR)
    (location :+ encodedPath).mkString(SEGMENT_SEPARATOR)
  }
}
