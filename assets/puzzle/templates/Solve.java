import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Feladatmuhely / Puzzle Workshop starter (Java 17).
 *
 * <p>Only reads the downloaded input. It contains no solution.
 * HU: Csak beolvassa a letoltott bemenetet. Megoldast nem tartalmaz.
 */
public final class Solve {

    private Solve() {
    }

    /** Reads the whole input; TODO: work out the two answers and print them. */
    public static void main(String[] args) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        StringBuilder input = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) {
            input.append(line).append('\n');
        }
        System.out.print(input);
    }
}
