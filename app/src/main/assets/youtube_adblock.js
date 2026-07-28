/**
 * AdShield EDU - YouTube Ad Blocker (JavaScript)
 * 
 * EDUCATIONAL PURPOSE ONLY
 * Demonstrates how JavaScript injection can intercept and block
 * ad-loading mechanisms on YouTube's mobile website.
 * 
 * Techniques used:
 * 1. Fetch API interception - blocks ad network requests
 * 2. XMLHttpRequest interception - blocks legacy ad requests
 * 3. DOM mutation observer - removes ad elements as they appear
 * 4. CSS injection - hides known ad containers
 */

(function() {
    'use strict';

    // ========================================
    // CONFIGURATION
    // ========================================

    const AD_URL_PATTERNS = [
        '/pagead/',
        '/ptracking',
        '/get_video_info.*ad',
        'googlesyndication.com',
        'doubleclick.net',
        'googleadservices.com',
        'youtube.com/api/stats/ads',
        'youtube.com/pagead/',
        '/ad_break',
        'google.com/pagead',
        '/generate_204',
        'play.google.com/log',
        '/api/stats/qoe',
        '/api/stats/watchtime',
        'youtube.com/get_midroll',
        '/youtubei/v1/player/ad',
    ];

    const AD_ELEMENT_SELECTORS = [
        'ytd-ad-slot-renderer',
        'ytd-promoted-sparkles-web-renderer',
        'ytd-promoted-sparkles-text-search-renderer',
        'ytd-display-ad-renderer',
        'ytd-statement-banner-renderer',
        'ytd-in-feed-ad-layout-renderer',
        'ytd-banner-promo-renderer',
        'ytd-video-masthead-ad-v3-renderer',
        'ytd-primetime-promo-renderer',
        '#player-ads',
        '.ytp-ad-module',
        '.ytp-ad-overlay-container',
        '.ytp-ad-overlay-slot',
        '.ytp-ad-text-overlay',
        '.ytp-ad-image-overlay',
        '.ytp-ad-skip-button-container',
        '.ytp-ad-preview-container',
        '.ytp-ad-message-container',
        '.video-ads',
        '#masthead-ad',
        '#merch-shelf',
        '#offer-module',
        'ytm-promoted-sparkles-web-renderer',
        'ytm-companion-ad-renderer',
        '.ytm-ad-break-module',
    ];

    let blockedCount = 0;
    const blockedUrls = [];

    // ========================================
    // HELPER: Log blocked items
    // ========================================

    function logBlocked(type, detail) {
        blockedCount++;
        const entry = {
            type: type,
            detail: detail.substring(0, 120),
            timestamp: Date.now()
        };
        blockedUrls.push(entry);

        // Communicate with Android WebView via console
        console.log('[AdShield-BLOCKED]' + JSON.stringify(entry));
    }

    // ========================================
    // TECHNIQUE 1: Fetch API Interception
    // ========================================

    const originalFetch = window.fetch;
    window.fetch = function(...args) {
        const url = (args[0] instanceof Request) ? args[0].url : String(args[0]);

        for (const pattern of AD_URL_PATTERNS) {
            if (url.includes(pattern)) {
                logBlocked('fetch', url);
                return Promise.resolve(new Response('', {
                    status: 200,
                    statusText: 'Blocked by AdShield EDU'
                }));
            }
        }

        return originalFetch.apply(this, args);
    };

    // ========================================
    // TECHNIQUE 2: XMLHttpRequest Interception
    // ========================================

    const originalXhrOpen = XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open = function(method, url, ...rest) {
        const urlStr = String(url);

        for (const pattern of AD_URL_PATTERNS) {
            if (urlStr.includes(pattern)) {
                logBlocked('xhr', urlStr);
                // Redirect to a blank response
                return originalXhrOpen.call(this, method, 'about:blank', ...rest);
            }
        }

        return originalXhrOpen.call(this, method, url, ...rest);
    };

    // ========================================
    // TECHNIQUE 3: DOM Mutation Observer
    // ========================================

    function removeAdElements() {
        let removed = 0;
        for (const selector of AD_ELEMENT_SELECTORS) {
            const elements = document.querySelectorAll(selector);
            elements.forEach(el => {
                if (el && el.parentNode) {
                    logBlocked('dom', selector);
                    el.style.display = 'none';
                    el.style.height = '0';
                    el.style.overflow = 'hidden';
                    removed++;
                }
            });
        }
        return removed;
    }

    // Run initial cleanup
    removeAdElements();

    // Watch for new ad elements being added
    const observer = new MutationObserver(function(mutations) {
        let shouldClean = false;
        for (const mutation of mutations) {
            if (mutation.addedNodes.length > 0) {
                shouldClean = true;
                break;
            }
        }
        if (shouldClean) {
            removeAdElements();
        }
    });

    // Start observing when DOM is ready
    function startObserver() {
        if (document.body) {
            observer.observe(document.body, {
                childList: true,
                subtree: true
            });
        } else {
            setTimeout(startObserver, 100);
        }
    }
    startObserver();

    // ========================================
    // TECHNIQUE 4: Video Ad Skip
    // ========================================

    // Periodically check for skippable ads and auto-skip
    setInterval(function() {
        // Try to click skip button
        const skipButtons = document.querySelectorAll(
            '.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button'
        );
        skipButtons.forEach(btn => {
            if (btn && btn.offsetParent !== null) {
                btn.click();
                logBlocked('skip', 'auto-skipped ad');
            }
        });

        // Check if video element is playing an ad
        const video = document.querySelector('video');
        if (video) {
            const adOverlay = document.querySelector('.ytp-ad-player-overlay');
            if (adOverlay && adOverlay.offsetParent !== null) {
                // Fast-forward through ad
                video.currentTime = video.duration || 0;
                logBlocked('fastforward', 'skipped video ad');
            }
        }
    }, 1000);

    // ========================================
    // STATUS REPORTING
    // ========================================

    // Report stats every 5 seconds
    setInterval(function() {
        console.log('[AdShield-STATS]' + JSON.stringify({
            totalBlocked: blockedCount,
            recentBlocked: blockedUrls.slice(-5)
        }));
    }, 5000);

    console.log('[AdShield] YouTube ad blocker initialized successfully');
})();
