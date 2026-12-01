/*
 * Feedback for the scan pages: a sound and a vibration per result, and the running check-in count.
 * Used by sales/scan/event/{qrcode,barcode,code}.html.
 */
var ScanFeedback = (function () {
    var audio = null;

    function tone(frequency, milliseconds) {
        try {
            audio = audio || new (window.AudioContext || window.webkitAudioContext)();
            var oscillator = audio.createOscillator();
            var gain = audio.createGain();
            oscillator.frequency.value = frequency;
            gain.gain.value = 0.15;
            oscillator.connect(gain);
            gain.connect(audio.destination);
            oscillator.start();
            oscillator.stop(audio.currentTime + milliseconds / 1000);
        } catch (e) {
            // No sound available (old browser, or no user interaction yet): the colour screen is enough.
        }
    }

    function vibrate(pattern) {
        if (navigator.vibrate) {
            navigator.vibrate(pattern);
        }
    }

    function updateCount(data) {
        var result = data && data.object;
        var element = document.getElementById('checkInCount');
        if (!element || !result || result.total === undefined) {
            return;
        }
        element.textContent = result.checkedIn + ' of ' + result.total + ' checked in';
    }

    return {
        success: function (data) {
            tone(880, 150);
            vibrate(100);
            updateCount(data);
        },
        alreadyScanned: function (data) {
            tone(440, 150);
            setTimeout(function () { tone(440, 150); }, 220);
            vibrate([100, 80, 100]);
            updateCount(data);
        },
        error: function () {
            tone(220, 400);
            vibrate([300, 100, 300]);
        }
    };
})();
