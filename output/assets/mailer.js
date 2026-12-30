/* HindiAnimestuff - EmailJS sender (comments + report form).
 * Talks to EmailJS' REST endpoint directly (what the SDK does internally), so:
 *  - no dependency on the jsdelivr CDN / SDK version (a blocked CDN used to break the whole page script),
 *  - works the same inside the Android WebView,
 *  - the real EmailJS error (status + text) is returned, so a failure is never a silent mystery.
 * The PRIVATE key is intentionally NOT used here: anything in browser code is public.
 * Dashboard checklist if sending fails:  Email Services -> reconnect the Gmail service,
 * Email Templates -> "To Email" filled, Account -> Security -> allow requests from browsers/apps.
 */
(function () {
  "use strict";
  var ENDPOINT = "https://api.emailjs.com/api/v1.0/email/send";

  // Different templates use different variable names - send every common alias so none renders blank.
  function withAliases(p) {
    var name = p.from_name || p.name || "Visitor";
    var msg = p.message || "";
    var out = {};
    for (var k in p) if (Object.prototype.hasOwnProperty.call(p, k)) out[k] = p[k];
    out.from_name = name; out.name = name; out.user_name = name; out.sender_name = name;
    out.message = msg; out.text = msg; out.comment = msg; out.body = msg;
    out.page_title = p.page_title || ""; out.title = p.page_title || ""; out.subject = "HindiAnimestuff: " + (p.page_title || "message");
    out.page_url = p.page_url || ""; out.url = p.page_url || ""; out.link = p.page_url || "";
    out.reply_to = p.reply_to || ""; out.email = p.reply_to || p.email || "";
    out.time = new Date().toLocaleString();
    return out;
  }

  window.HA_MAIL = {
    /** @returns Promise<void>  rejects with {status, text} */
    send: function (serviceId, templateId, publicKey, params) {
      return fetch(ENDPOINT, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          service_id: serviceId,
          template_id: templateId,
          user_id: publicKey,
          template_params: withAliases(params || {})
        })
      }).then(function (r) {
        return r.text().then(function (t) {
          if (r.ok) return;
          throw { status: r.status, text: t || r.statusText };
        });
      }, function (e) {
        throw { status: 0, text: "Network error: " + (e && e.message ? e.message : e) };
      });
    },
    /** short human hint for the most common EmailJS failures */
    hint: function (err) {
      var t = String((err && err.text) || "").toLowerCase();
      if (t.indexOf("non-browser") > -1) return "EmailJS: enable 'Allow EmailJS API for non-browser applications' (Account > Security).";
      if (t.indexOf("public key") > -1 || t.indexOf("user_id") > -1) return "EmailJS: public key is wrong.";
      if (t.indexOf("gmail") > -1 || t.indexOf("invalid grant") > -1 || t.indexOf("authentication") > -1) return "EmailJS: reconnect the Gmail service (Email Services).";
      if (t.indexOf("recipients address is empty") > -1 || t.indexOf("to email") > -1) return "EmailJS: fill 'To Email' in the template.";
      if (t.indexOf("template") > -1) return "EmailJS: template id not found.";
      return "";
    }
  };
})();
