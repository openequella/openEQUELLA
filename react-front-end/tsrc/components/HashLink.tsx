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
import * as React from "react";
import { ReactNode } from "react";
import { Link } from "react-router";

/**
 * How long to keep watching for the target element before giving up.
 */
const ELEMENT_WAIT_TIMEOUT = 10000;

const HASH_SEPARATOR = "#";

/**
 * The element id a link target points at, or an empty string when it carries no hash.
 */
const hashTargetOf = (to: string): string =>
  to.split(HASH_SEPARATOR).slice(1).join(HASH_SEPARATOR);

/**
 * Whether a click is one the router will handle itself, rather than one the browser should be left
 * to deal with - a middle click, or a modifier-click opening a new tab. Mirrors the rule
 * react-router's own `Link` applies.
 */
const isRouterHandledClick = (event: React.MouseEvent): boolean =>
  !event.defaultPrevented &&
  event.button === 0 &&
  !(event.metaKey || event.altKey || event.ctrlKey || event.shiftKey);

/**
 * Resolve with the element identified by `id` once it is in the document, or with `undefined` if
 * it has not appeared within `ELEMENT_WAIT_TIMEOUT`. The document is watched rather than simply
 * searched, because the content holding the element is usually still loading when a navigation
 * completes. Aborting `signal` stops the watch, which matters because the navigation that started
 * it unmounts the link - without that, a much later element of the same id, on a page the user has
 * since moved to, would be scrolled to and focused.
 */
const waitForElement = (
  id: string,
  signal: AbortSignal,
): Promise<HTMLElement | undefined> => {
  const lookup = () => document.getElementById(id) ?? undefined;

  const alreadyPresent = lookup();
  if (alreadyPresent) {
    return Promise.resolve(alreadyPresent);
  }

  return new Promise((resolve) => {
    const tearDowns: Array<() => void> = [];
    const settle = (element: HTMLElement | undefined) => {
      tearDowns.forEach((stop) => stop());
      resolve(element);
    };

    const observer = new MutationObserver(() => {
      const element = lookup();
      if (element) {
        settle(element);
      }
    });
    observer.observe(document, { childList: true, subtree: true });
    tearDowns.push(() => observer.disconnect());

    const giveUpTimer = window.setTimeout(
      () => settle(undefined),
      ELEMENT_WAIT_TIMEOUT,
    );
    tearDowns.push(() => window.clearTimeout(giveUpTimer));

    const abandon = () => settle(undefined);
    signal.addEventListener("abort", abandon);
    tearDowns.push(() => signal.removeEventListener("abort", abandon));
  });
};

/**
 * Bring `element` into view, and move focus to it so that keyboard and screen reader users end up
 * where sighted users have just been scrolled to. An element which is not otherwise focusable is
 * made programmatically focusable, which leaves it out of the normal tab order. The scroll is
 * animated only for users who have not asked for reduced motion.
 */
const scrollToAndFocus = (element: HTMLElement): void => {
  const prefersReducedMotion = window.matchMedia(
    "(prefers-reduced-motion: reduce)",
  ).matches;

  element.scrollIntoView({
    behavior: prefersReducedMotion ? "auto" : "smooth",
  });

  if (!element.hasAttribute("tabindex")) {
    element.tabIndex = -1;
  }
  element.focus({ preventScroll: true });
};

export interface HashLinkProps {
  /**
   * Target route, including the `#<id>` fragment identifying the element to scroll to.
   */
  to: string;
  /**
   * The content of the link.
   */
  children: ReactNode;
}

/**
 * A router `Link` which, once it has navigated, smoothly scrolls the element named by the link's
 * hash fragment into view.
 */
export const HashLink = ({ to, children }: HashLinkProps) => {
  const elementId = hashTargetOf(to);
  const watchRef = React.useRef<AbortController>(undefined);

  // The click navigates away, unmounting this link while it is still watching for the target.
  React.useEffect(() => () => watchRef.current?.abort(), []);

  const revealHashTarget = async (
    event: React.MouseEvent<HTMLAnchorElement>,
  ) => {
    if (!elementId || !isRouterHandledClick(event)) {
      return;
    }

    watchRef.current?.abort();
    watchRef.current = new AbortController();

    const element = await waitForElement(elementId, watchRef.current.signal);
    if (element) {
      scrollToAndFocus(element);
    }
  };

  return (
    <Link to={to} onClick={revealHashTarget}>
      {children}
    </Link>
  );
};
