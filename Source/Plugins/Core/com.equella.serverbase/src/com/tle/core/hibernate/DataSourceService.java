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

package com.tle.core.hibernate;

public interface DataSourceService {
  ExtendedDialect getDialect();

  DataSourceHolder getSystemDataSource();

  DataSourceHolder getDataSource(String url, String username, String password);

  String getSystemUrl();

  String getSystemUsername();

  String getSystemPassword();

  String getDriverClass();

  /**
   * Evicts the cached pool for these connection details and closes it. Does nothing if no pool is
   * cached, and never closes the system pool.
   *
   * @param url the JDBC URL
   * @param username the database username
   * @param password the database password
   */
  void removeDataSource(String url, String username, String password);
}
