package com.krikbuzz.live.ai;

public record CommentaryMessage(
        String type,
        String matchId,
        int seq,
        String text
) {
    public static CommentaryMessage of(String matchId, int seq, String text) {
        return new CommentaryMessage("commentary", matchId, seq, text);
    }
}
