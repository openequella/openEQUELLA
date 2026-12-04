(($) => {
  const decodeUrlWithoutHash = (url) => {
    const withoutHash = url.replace(/#.*$/, "");

    try {
      return decodeURIComponent(withoutHash);
    } catch {
      return withoutHash;
    }
  };

  $.widget("ui.tabs", $.ui.tabs, {
    _isLocal(anchor) {
      const anchorUrl = decodeUrlWithoutHash(anchor.href);
      const locationUrl = decodeUrlWithoutHash(window.location.href);

      // oEQ's <base href> resolves fragment links against the institution
      // root. Preserve the existing prefix comparison for inline tabs.
      return (
        anchor.hash.length > 1 &&
        locationUrl.startsWith(anchorUrl)
      );
    },
  });
})(jQuery);
