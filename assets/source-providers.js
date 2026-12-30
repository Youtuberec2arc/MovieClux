/* HindiAnimestuff direct-source registry.
 * Only explicitly enabled direct-media hosts are accepted. Embed-page resolvers
 * must be implemented separately against a documented, authorized provider API.
 */
(function (global) {
  "use strict";
  var config = {
    schemaVersion: 1,
    providers: [
      { id: "existing-workers-direct", type: "direct", hosts: ["workers.dev"], enabled: true }
    ]
  };
  function allowed(url) {
    try {
      var u = new URL(url, global.location && global.location.href);
      if (u.protocol !== "https:" && u.protocol !== "http:") return false;
      var host = (u.hostname || "").toLowerCase();
      return config.providers.some(function (p) {
        return p.enabled && p.type === "direct" && p.hosts.some(function (suffix) {
          suffix = suffix.toLowerCase();
          return host === suffix || host.endsWith("." + suffix);
        });
      });
    } catch (_) { return false; }
  }
  global.HASourceRegistry = Object.freeze({ isAllowedDirectUrl: allowed, config: config });
})(window);
