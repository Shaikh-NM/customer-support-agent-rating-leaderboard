import java.util.*;
import java.util.regex.Pattern;

public class AgentRatingLeaderboard {

    private static final Pattern DATE = Pattern.compile("\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])");
    private static final Pattern MONTH = Pattern.compile("\\d{4}-(0[1-9]|1[0-2])");

    /** Running totals; only sum and count are stored, never individual ratings. */
    private static final class Stats {
        long sum = 0;
        long count = 0;

        void add(int rating) {
            sum += rating;
            count++;
        }

        /** Average rounded half-up to one decimal, as an integer number of tenths (43 => 4.3). */
        int tenths() {
            // round(sum * 10 / count) with half-up, using integers only (no floating-point error)
            return (int) ((sum * 20 + count) / (2 * count));
        }
    }

    private static final class Entry {
        final String agent;
        final int tenths;

        Entry(String agent, int tenths) {
            this.agent = agent;
            this.tenths = tenths;
        }

        String format() {
            return agent + "," + (tenths / 10) + "." + (tenths % 10);
        }
    }

    private final Map<String, Stats> overall = new HashMap<>();
    // "YYYY-MM" -> agent -> stats
    private final Map<String, Map<String, Stats>> byMonth = new HashMap<>();

    /** Invalid input (blank agent, rating outside 1..5, malformed date) is ignored. */
    public synchronized void rateAgent(String agentName, int rating, String date) {
        if (agentName == null || agentName.trim().isEmpty()) return;
        if (rating < 1 || rating > 5) return;
        if (date == null || !DATE.matcher(date).matches()) return;

        overall.computeIfAbsent(agentName, k -> new Stats()).add(rating);
        byMonth.computeIfAbsent(date.substring(0, 7), k -> new HashMap<>())
                .computeIfAbsent(agentName, k -> new Stats())
                .add(rating);
    }

    public synchronized List<String> getAverageRatings() {
        return rank(overall);
    }

    public synchronized List<String> getBestAgentsByMonth(String month) {
        if (month == null || !MONTH.matcher(month).matches()) return new ArrayList<>();
        Map<String, Stats> stats = byMonth.get(month);
        return stats == null ? new ArrayList<>() : rank(stats);
    }

    /** Highest displayed average first; equal displayed averages are ordered by agent name. */
    private List<String> rank(Map<String, Stats> stats) {
        List<Entry> entries = new ArrayList<>(stats.size());
        for (Map.Entry<String, Stats> e : stats.entrySet()) {
            entries.add(new Entry(e.getKey(), e.getValue().tenths()));
        }
        entries.sort((a, b) -> a.tenths != b.tenths
                ? Integer.compare(b.tenths, a.tenths)
                : a.agent.compareTo(b.agent));

        List<String> out = new ArrayList<>(entries.size());
        for (Entry e : entries) out.add(e.format());
        return out;
    }

    public static void main(String[] args) {
        AgentRatingLeaderboard l1 = new AgentRatingLeaderboard();
        l1.rateAgent("Alice", 5, "2025-03-12");
        l1.rateAgent("Bob", 4, "2025-03-13");
        l1.rateAgent("Alice", 3, "2025-03-15");
        l1.rateAgent("Bob", 5, "2025-03-18");
        System.out.println(l1.getAverageRatings()); // [Bob,4.5, Alice,4.0]

        AgentRatingLeaderboard l2 = new AgentRatingLeaderboard();
        l2.rateAgent("Alice", 5, "2025-02-02");
        l2.rateAgent("Bob", 3, "2025-02-05");
        l2.rateAgent("Charlie", 4, "2025-02-10");
        l2.rateAgent("Bob", 5, "2025-03-12");
        l2.rateAgent("Alice", 2, "2025-03-15");
        System.out.println(l2.getBestAgentsByMonth("2025-02")); // [Alice,5.0, Charlie,4.0, Bob,3.0]

        // Rounding: A = 13/3 = 4.33 -> 4.3; B = 87/20 = 4.35 -> 4.4 (half-up)
        AgentRatingLeaderboard l3 = new AgentRatingLeaderboard();
        for (int r : new int[]{5, 4, 4}) l3.rateAgent("A", r, "2025-01-01");
        for (int i = 0; i < 20; i++) l3.rateAgent("B", i < 13 ? 4 : 5, "2025-01-01"); // 13*4 + 7*5 = 87
        System.out.println(l3.getAverageRatings()); // [B,4.4, A,4.3]
    }
}