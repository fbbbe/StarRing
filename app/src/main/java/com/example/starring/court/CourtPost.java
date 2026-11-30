package com.example.starring.court;

/**
 * 우주 재판장에 올라온 갈등(블랙홀) 한 건.
 * 나중에 Firestore 문서로 바로 매핑할 수 있도록 public 필드 + 기본 생성자를 둠.
 */
public class CourtPost {

    public static final int VOTE_NONE = 0;
    public static final int VOTE_A = 1;
    public static final int VOTE_B = 2;

    public String id;
    public String title;
    public String situation;
    public String positionA;
    public String positionB;
    public String galaxyName;
    public int votesA;
    public int votesB;
    public long createdAt;
    public long resolvedAt;      // 화해한 시각 (0 = 아직 화해 전)
    public boolean mine;         // 내가 만든 블랙홀인지 (화해는 만든 사람만)
    public String myLesson;      // 내가 쓴 배운점 (null = 아직 안 씀)
    public String partnerLesson; // 상대가 쓴 배운점 (null = 아직 안 씀)

    // 내가 어느 쪽에 투표했는지 (익명 투표라 로컬 상태로만 관리)
    public int myVote = VOTE_NONE;

    // Firestore용 기본 생성자
    public CourtPost() {
    }

    public CourtPost(String id, String title, String situation,
                     String positionA, String positionB, String galaxyName,
                     int votesA, int votesB, long createdAt) {
        this.id = id;
        this.title = title;
        this.situation = situation;
        this.positionA = positionA;
        this.positionB = positionB;
        this.galaxyName = galaxyName;
        this.votesA = votesA;
        this.votesB = votesB;
        this.createdAt = createdAt;
    }

    public int totalVotes() {
        return votesA + votesB;
    }

    // 투표가 없으면 50 : 50 으로 보여줌
    public int percentA() {
        int total = totalVotes();
        if (total == 0) {
            return 50;
        }
        return Math.round(votesA * 100f / total);
    }

    public int percentB() {
        return 100 - percentA();
    }

    // 무기한 진행: 화해 완료 여부만 투표 종료 조건이다.
    // 기존 화면 코드와의 호환을 위해 함수명은 유지한다.
    public boolean isExpired() {
        return isResolved();
    }

    public boolean isResolved() {
        return resolvedAt > 0;
    }

    // 화해 완료 시점에 돌아온 별 개수 (화해한 시각까지 삼킨 만큼)
    public int returnedStars(int availableStars) {
        if (!isResolved()) {
            return 0;
        }
        return StarConsumption.swallowed(createdAt, 0, resolvedAt, availableStars);
    }

    // 지금 삼킨 별 개수 (availableStars = 은하계의 애기별 수)
    public int swallowedStars(int availableStars) {
        return StarConsumption.swallowed(createdAt, resolvedAt,
                System.currentTimeMillis(), availableStars);
    }

    // 마감 시각을 계산하거나 남은 시간을 표시하지 않는다.
}
