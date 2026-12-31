package com.acme.workreport.unit;

import com.acme.workreport.whatsapp.MessageChunker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MessageChunkerTest {

    private final MessageChunker chunker = new MessageChunker();

    @Test
    void shortMessageStaysInOnePart() {
        assertThat(chunker.split("hello\n\nworld", 1000)).containsExactly("hello\n\nworld");
    }

    @Test
    void longMessageIsSplitOnParagraphBoundariesAndEveryPartFits() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            sb.append("Paragraph ").append(i).append(" ").append("x".repeat(80));
            if (i < 49) {
                sb.append("\n\n");
            }
        }
        List<String> parts = chunker.split(sb.toString(), 500);
        assertThat(parts.size()).isGreaterThan(1);
        assertThat(parts).allSatisfy(p -> assertThat(p.length()).isLessThanOrEqualTo(500));
        assertThat(String.join("\n\n", parts)).isEqualTo(sb.toString());
    }

    @Test
    void singleHugeParagraphIsHardSplitWithoutLosingText() {
        String text = ("word ".repeat(400)).trim();
        List<String> parts = chunker.split(text, 300);
        assertThat(parts).allSatisfy(p -> assertThat(p.length()).isLessThanOrEqualTo(300));
        assertThat(String.join(" ", parts).replaceAll("\\s+", " ")).isEqualTo(text);
    }

    @Test
    void splittingIsDeterministicSoRetriesResumeAtTheRightPart() {
        String text = "a".repeat(250) + "\n\n" + "b".repeat(250) + "\n\n" + "c".repeat(250);
        assertThat(chunker.split(text, 300)).isEqualTo(chunker.split(text, 300));
    }

    @Test
    void doesNotSplitInsideSurrogatePairs() {
        String text = "😀".repeat(400); // 800 UTF-16 units, no spaces or newlines
        List<String> parts = chunker.split(text, 301);
        assertThat(parts).allSatisfy(p -> assertThat(p.codePoints().count() * 2).isEqualTo((long) p.length()));
    }
}
