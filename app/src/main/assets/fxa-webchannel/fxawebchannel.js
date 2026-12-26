/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

(function () {
  var port = browser.runtime.connectNative("modafoxFxaWebchannel");

  port.onMessage.addListener(function (event) {
    window.dispatchEvent(
      new CustomEvent("WebChannelMessageToContent", {
        detail: JSON.stringify(event)
      })
    );
  });

  window.addEventListener("WebChannelMessageToChrome", function (e) {
    try {
      var detail = typeof e.detail === "string" ? JSON.parse(e.detail) : e.detail;
      port.postMessage(detail);
    } catch (err) {}
  });
})();
