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
// This is EQUELLA code guys, so don't bother looking for it on the JQuery
// Plug-ins site.  It hides and replicates a fake select list to allow for
// option text to wrap (see issue #2047).  You should make sure that both
// width and height styles are set on the select so that it knows how to
// wrap correctly.
//
// Usage: $("select").fakeselect();
//
jQuery.fn.fakeselect = function () {
  return this.each(function () {
    var select = jQuery(this);

    var list = jQuery("<ul></ul>");
    jQuery("option", select).each(function () {
      jQuery("<li></li>")
        .text(jQuery(this).text())
        .appendTo(list)
        .on("click", function () {
          jQuery(this)
            .siblings("li.selected")
            .removeClass("selected")
            .end()
            .addClass("selected");

          var options = select.get(0).options;
          jQuery.each(options, function () {
            this.selected = false;
          });
          options[jQuery("li", list).index(this)].selected = true;
        });
    });

    var wrapper = jQuery('<div class="fakeselect"></div>')
      .append(list)
      .css({
        width: select.css("width"),
        height: select.css("height"),
      });
    select.hide().after(wrapper);
  });
};
