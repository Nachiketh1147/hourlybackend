package com.acme.workreport.whatsapp;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** Splits a long message into parts that fit WhatsApp's text limit, preferring paragraph boundaries. Deterministic. */
@Component
public class MessageChunker {

    public List<String> split(String text, int max) {
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String paragraph : text.split("\n\n", -1)) {
            for (String piece : hardSplit(paragraph, max)) {
                if (current.length() == 0) {
                    current.append(piece);
                } else if (current.length() + 2 + piece.length() <= max) {
                    current.append("\n\n").append(piece);
                } else {
                    chunks.add(current.toString());
                    current = new StringBuilder(piece);
                }
            }
        }
        if (current.length() > 0) {
            chunks.add(current.toString());
        }
        return chunks.isEmpty() ? List.of(text) : chunks;
    }

    private List<String> hardSplit(String s, int max) {
        List<String> parts = new ArrayList<>();
        String rest = s;
        while (rest.length() > max) {
            int cut = rest.lastIndexOf('\n', max);
            if (cut < max / 2) {
                cut = rest.lastIndexOf(' ', max);
            }
            if (cut < max / 2) {
                cut = max;
            }
            if (cut > 0 && Character.isHighSurrogate(rest.charAt(cut - 1))) {
                cut--;
            }
            parts.add(rest.substring(0, cut));
            rest = rest.substring(cut).stripLeading();
        }
        parts.add(rest);
        return parts;
    }
}
