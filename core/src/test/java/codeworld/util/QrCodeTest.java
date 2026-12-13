package codeworld.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.Decoder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The codes are read back by an independent decoder. */
class QrCodeTest {

    private static String read(QrCode qr) throws Exception {
        BitMatrix m = new BitMatrix(qr.size());
        for (int y = 0; y < qr.size(); y++) {
            for (int x = 0; x < qr.size(); x++) {
                if (qr.dark(x, y)) {
                    m.set(x, y);
                }
            }
        }
        return new Decoder().decode(m).getText();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 17, 18, 100, 230, 231, 271, 600, 1000, 1465, 1800, 2303, 2700, QrCode.MAX_BYTES})
    void everySizeReadsBack(int length) throws Exception {
        StringBuilder sb = new StringBuilder();
        SeededRandom random = new SeededRandom(length);
        while (sb.length() < length) {
            sb.append((char) ('!' + random.nextInt(90)));
        }
        QrCode qr = QrCode.of(sb.toString().getBytes(StandardCharsets.UTF_8));
        assertThat((qr.size() - 17) % 4).isZero();
        assertThat(read(qr)).isEqualTo(sb.toString());
    }

    @Test
    void tooMuchDataIsRefused() {
        assertThatThrownBy(() -> QrCode.of(new byte[QrCode.MAX_BYTES + 1])).isInstanceOf(IllegalArgumentException.class);
    }
}
