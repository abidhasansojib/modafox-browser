/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

(function () {
  var customReg = null;
  var bgPort = browser.runtime.connectNative("modafoxFxaWebchannelBg");

  bgPort.onMessage.addListener(async function (message) {
    if (!message || message.type !== "overrideFxAServer") return;
    if (customReg) {
      try {
        await customReg.unregister();
      } catch (e) {}
      customReg = null;
    }
    var url = typeof message.url === "string" ? message.url.trim() : "";
    if (url) {
      try {
        var parsed = new URL(url);
        if (parsed.origin !== "https://accounts.firefox.com") {
          customReg = await browser.contentScripts.register({
            matches: [parsed.origin + "/*"],
            js: [{ file: "fxawebchannel.js" }],
            runAt: "document_start"
          });
        }
      } catch (e) {}
    }
    try {
      bgPort.postMessage({ type: "ready" });
    } catch (e) {}
  });
})();
