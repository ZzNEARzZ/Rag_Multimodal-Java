import org.apache.tika.Tika;
import java.io.File;
import java.io.ByteArrayInputStream;

public class TestTika {
    public static void main(String[] args) throws Exception {
        Tika tika = new Tika();
        System.out.println(tika.detect(new byte[]{80, 75, 3, 4, 20}, "test.xlsx"));
        System.out.println(tika.detect(new ByteArrayInputStream(new byte[]{80, 75, 3, 4, 20}), "test.xlsx"));
    }
}
