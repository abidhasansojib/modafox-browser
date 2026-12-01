(function() {
    if (window.__modafoxLinkTrackerInstalled) return;
    window.__modafoxLinkTrackerInstalled = true;
    window.__modafoxLastTouchedLinkText = '';
    document.addEventListener('touchstart', function(e) {
        var el = e.target;
        while (el) {
            if (el.tagName === 'A') {
                window.__modafoxLastTouchedLinkText = (el.textContent || '').trim().replace(/\s+/g, ' ').substring(0, 200);
                return;
            }
            el = el.parentElement;
        }
    }, true);
})();
