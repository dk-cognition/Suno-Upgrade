/*
 * Prompt expansion rules.
 *
 * Evaluated by the Nashorn engine at startup; see PromptTemplateEngine. The
 * prompt team edits this file directly and ships it as a resource bundle, so it
 * must stay ECMAScript 5.1 compatible.
 */

var CHECKPOINTS = {
    'synthwave': 'chirp-v2-retro',
    'lo-fi': 'chirp-v2-lofi',
    'orchestral': 'chirp-v2-orch',
    'metal': 'chirp-v2-heavy'
};

var DEFAULT_CHECKPOINT = 'chirp-v2';

function chooseCheckpoint(styleTags) {
    if (!styleTags) {
        return DEFAULT_CHECKPOINT;
    }
    for (var i = 0; i < styleTags.length; i++) {
        var tag = String(styleTags[i]).toLowerCase();
        if (CHECKPOINTS[tag]) {
            return CHECKPOINTS[tag];
        }
    }
    return DEFAULT_CHECKPOINT;
}

function expand(prompt, context) {
    var parts = [];
    parts.push('style: ' + joinTags(prompt.styleTags));

    if (prompt.bpm) {
        parts.push('tempo: ' + prompt.bpm + ' bpm');
    }
    if (prompt.key) {
        parts.push('key: ' + prompt.key);
    }
    parts.push(prompt.instrumental ? 'arrangement: instrumental' : 'arrangement: vocal-led');

    if (context && context.durationSeconds) {
        parts.push('duration: ' + context.durationSeconds + 's');
    }
    if (context && context.mood) {
        parts.push('mood: ' + context.mood);
    }

    parts.push('brief: ' + (prompt.text || 'untitled session'));
    return parts.join(' | ');
}

function joinTags(styleTags) {
    if (!styleTags || styleTags.length === 0) {
        return 'unspecified';
    }
    var out = [];
    for (var i = 0; i < styleTags.length; i++) {
        out.push(String(styleTags[i]));
    }
    return out.join(', ');
}
