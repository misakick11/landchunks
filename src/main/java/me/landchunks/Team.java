package me.landchunks;

import net.kyori.adventure.text.format.NamedTextColor;

import java.awt.Color;

/** 땅따먹기 4팀 */
public enum Team {
    RED("빨강", 'R', new Color(210, 45, 45), NamedTextColor.RED),
    YELLOW("노랑", 'Y', new Color(245, 205, 40), NamedTextColor.YELLOW),
    BLUE("파랑", 'B', new Color(50, 95, 225), NamedTextColor.BLUE),
    GREEN("초록", 'G', new Color(50, 175, 75), NamedTextColor.GREEN);

    public final String label;
    public final char code;
    public final Color color;
    public final NamedTextColor chatColor;

    Team(String label, char code, Color color, NamedTextColor chatColor) {
        this.label = label;
        this.code = code;
        this.color = color;
        this.chatColor = chatColor;
    }

    /** 저장 파일의 글자 하나를 팀으로 ('.' 이나 모르는 글자는 주인 없음) */
    public static Team fromCode(char c) {
        for (Team t : values()) {
            if (t.code == c) {
                return t;
            }
        }
        return null;
    }

    /** red / r / 빨강 처럼 입력한 글자를 팀으로 (못 찾으면 null) */
    public static Team parse(String s) {
        if (s == null) {
            return null;
        }
        String in = s.trim().toLowerCase();
        for (Team t : values()) {
            if (in.equals(t.name().toLowerCase())
                    || in.equals(String.valueOf(t.code).toLowerCase())
                    || in.equals(t.label)) {
                return t;
            }
        }
        return null;
    }
}
