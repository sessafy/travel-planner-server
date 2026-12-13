package com.sessafy.travelplanner.member.application;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

// 닉네임 단어 목록. 노션 "닉네임 생성 정책"의 형용사 100개, 명사 200개를
// resources/nickname/*.txt에 한 줄에 하나씩 옮겨 두었다. 단어를 바꾸려면 파일을 고쳐 배포한다.
// 서버가 켜질 때 한 번 읽고, 그 뒤로는 바뀌지 않는 목록이라 여러 요청이 같이 읽어도 안전하다.
@Component
public class NicknameWords {

    private final List<String> adjectives;
    private final List<String> nouns;

    public NicknameWords() {
        this(readLines("nickname/adjectives.txt"), readLines("nickname/nouns.txt"));
    }

    // 테스트에서 짧은 목록을 넣을 때 쓴다.
    public NicknameWords(List<String> adjectives, List<String> nouns) {
        if (adjectives.isEmpty() || nouns.isEmpty()) {
            throw new IllegalStateException("닉네임 단어 목록이 비어 있습니다");
        }
        this.adjectives = List.copyOf(adjectives);
        this.nouns = List.copyOf(nouns);
    }

    public List<String> adjectives() {
        return adjectives;
    }

    public List<String> nouns() {
        return nouns;
    }

    private static List<String> readLines(String path) {
        try {
            String content = new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
            return content.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
        } catch (IOException e) {
            throw new UncheckedIOException("닉네임 단어 파일을 읽지 못했습니다: " + path, e);
        }
    }
}
