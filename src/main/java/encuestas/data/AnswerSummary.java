package encuestas.data;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Resultados de una encuesta: número de respuestas por calificación, de 5 a 1 estrellas, y su
 * media.
 */
public final class AnswerSummary {

    /** Respuestas que recibió una calificación concreta. */
    public record StarCount(int stars, long count) {
    }

    private static final int MAX_STARS = 5;

    private final List<StarCount> counts;

    private AnswerSummary(List<StarCount> counts) {
        this.counts = counts;
    }

    public static AnswerSummary of(Map<Integer, Long> countByStars) {
        return new AnswerSummary(IntStream.range(0, MAX_STARS)
                .map(i -> MAX_STARS - i)
                .mapToObj(stars -> new StarCount(stars, countByStars.getOrDefault(stars, 0L)))
                .toList());
    }

    public List<StarCount> getCounts() {
        return counts;
    }

    public long getTotalCount() {
        return counts.stream().mapToLong(StarCount::count).sum();
    }

    /** Media de estrellas; 0 si aún no hay respuestas. */
    public double getAverage() {
        long total = getTotalCount();
        return total == 0 ? 0 : (double) counts.stream().mapToLong(c -> c.stars() * c.count()).sum() / total;
    }
}
