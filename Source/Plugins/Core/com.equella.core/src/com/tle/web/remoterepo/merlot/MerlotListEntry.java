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

package com.tle.web.remoterepo.merlot;

import com.tle.core.guice.Bind;
import com.tle.core.remoterepo.merlot.service.impl.MerlotSearchResult;
import com.tle.web.itemlist.MetadataEntry;
import com.tle.web.remoterepo.RemoteRepoListEntry;
import com.tle.web.resources.PluginResourceHelper;
import com.tle.web.resources.ResourcesService;
import com.tle.web.sections.render.Label;
import com.tle.web.sections.render.TextLabel;
import com.tle.web.sections.render.TextUtils;
import com.tle.web.sections.standard.model.HtmlLinkState;
import com.tle.web.sections.standard.model.SimpleBookmark;
import com.tle.web.sections.standard.renderers.LinkRenderer;
import java.util.List;

@Bind
public class MerlotListEntry extends RemoteRepoListEntry<MerlotSearchResult> {
  private static final PluginResourceHelper resources =
      ResourcesService.getResourceHelper(MerlotListEntry.class);

  @Override
  public Label getDescription() {
    final String desc = TextUtils.INSTANCE.ensureWrap(result.getDescription(), 200, -1, true);
    return new TextLabel(desc, true);
  }

  @Override
  public List<MetadataEntry> getMetadata() {
    final List<MetadataEntry> entries = super.getMetadata();

    // we need to choosy about what to display in the search results (hence
    // the commented out lines)

    final String detailUrl = result.getDetailUrl();
    if (detailUrl != null) {
      final HtmlLinkState state =
          new HtmlLinkState(new TextLabel(detailUrl), new SimpleBookmark(detailUrl));
      state.setTarget(HtmlLinkState.TARGET_BLANK);
      addField(entries, "result.detailurl", new LinkRenderer(state));
    }
    final String url = result.getUrl();
    if (url != null) {
      final HtmlLinkState state =
          new HtmlLinkState(new TextLabel(url), new SimpleBookmark(result.getUrl()));
      state.setTarget(HtmlLinkState.TARGET_BLANK);
      addField(entries, "result.url", new LinkRenderer(state));
    }

    return entries;
  }

  @Override
  protected String getKeyPrefix() {
    return resources.pluginId() + ".";
  }
}
