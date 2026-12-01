(function() {
    if (window.__modafoxNotifInstalled) return;
    window.__modafoxNotifInstalled = true;
    var _seq = 0;
    var _pending = {};
    function ModaFoxNotification(title, options) {
        if (!(this instanceof ModaFoxNotification)) return;
        options = options || {};
        ModaFoxNotificationBridge.postNotification(
            String(title || ''),
            String(options.body || ''),
            String(options.tag || ''),
            String(window.location.hostname || '')
        );
    }
    ModaFoxNotification.prototype.close = function() {};
    Object.defineProperty(ModaFoxNotification, 'permission', {
        get: function() {
            return ModaFoxNotificationBridge.getPermissionState(String(window.location.hostname || ''));
        },
        configurable: true
    });
    ModaFoxNotification.requestPermission = function(callback) {
        var id = String(++_seq);
        return new Promise(function(resolve) {
            _pending[id] = function(result) {
                delete _pending[id];
                if (typeof callback === 'function') callback(result);
                resolve(result);
            };
            ModaFoxNotificationBridge.requestPermission(id, String(window.location.hostname || ''));
        });
    };
    window._ModaFoxResolvePermission = function(id, result) {
        var cb = _pending[String(id)];
        if (cb) cb(result);
    };
    window.Notification = ModaFoxNotification;
})();
