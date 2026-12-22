package ged.shell;

import ged.model.Genealogy;
import ged.text.Style;
import ged.vfs.FileSystem;
import ged.vfs.Navigator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// `show` lists events by date, whatever order the file wrote them in.
/// Tomás's facts were typed in backwards, with his occupation undated.
class EventOrderTest {
    static final String GED = """
            0 HEAD
            0 @I1@ INDI
            1 NAME Tomás Iker /Fábregas/
            1 SEX M
            1 BURI
            2 DATE 1900
            1 OCCU Carpenter
            1 DEAT
            2 DATE 12 MAR 1900
            1 RESI
            2 DATE 1880
            2 PLAC Segovia
            1 CHR
            2 DATE 3 JUN 1850
            1 BIRT
            2 DATE 1850
            1 FAMS @F1@
            0 @I2@ INDI
            1 NAME Elvira /Cuenca/
            1 SEX F
            1 RESI
            2 DATE @#DJULIAN@ 20 DEC 1700
            2 PLAC Julian
            1 RESI
            2 DATE 25 DEC 1700
            2 PLAC Gregorian
            1 CENS
            2 DATE 1910
            2 PLAC first
            1 CENS
            2 DATE 1910
            2 PLAC second
            1 FAMS @F1@
            0 @F1@ FAM
            1 HUSB @I1@
            1 WIFE @I2@
            1 DIV
            2 DATE 1890
            1 MARR
            2 DATE 1875
            1 ENGA
            2 DATE 1874
            0 TRLR
            """;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private Shell shell;

    @BeforeEach
    void setUp() {
        var g = Genealogy.of(GED);
        var ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        shell = new Shell(new Navigator(new FileSystem(g), g.person("I1")), ps, ps, Style.PLAIN);
    }

    private String run(String line) {
        out.reset();
        shell.execute(line);
        return out.toString(StandardCharsets.UTF_8);
    }

    /// The labels, in the order their lines appear in `text`.
    private static List<String> order(String text, List<String> labels) {
        var lines = text.lines().toList();
        return lines.stream().map(String::strip)
                .flatMap(l -> labels.stream().filter(lab -> l.startsWith(lab + " ")))
                .toList();
    }

    private static void assertOrder(List<String> expected, String text) {
        assertEquals(expected, order(text, expected), text);
    }

    @Test
    void personEventsByDateUndatedStayPut() {
        // file: Buried, Occupation (no date), Died, Residence, Christened, Born
        assertOrder(List.of("Born", "Occupation", "Christened", "Residence", "Died", "Buried"), run("show"));
    }

    @Test
    void birthBeforeChristeningAndDeathBeforeBurialWithinAYear() {
        var r = run("show");
        // `BIRT 1850` has no month, `CHR 3 JUN 1850` has one: birth still first
        assertTrue(r.indexOf("Born") < r.indexOf("Christened"), r);
        // `DEAT 12 MAR 1900` before `BURI 1900`
        assertTrue(r.indexOf("Died") < r.indexOf("Buried"), r);
    }

    @Test
    void familyEventsByDateOnTheFamilyAndOnEachSpouse() {
        var expected = List.of("Engaged", "Married", "Divorced");
        assertOrder(expected, run("show /families/F1"));
        assertOrder(expected, run("show"));
        assertOrder(expected, run("show /people/I2"));
    }

    @Test
    void otherCalendarsSortByTheirGregorianDay() {
        // Julian 20 DEC 1700 is Gregorian 31 DEC 1700, after Gregorian 25 DEC
        var r = run("show /people/I2");
        assertTrue(r.indexOf("Gregorian") < r.indexOf("Julian"), r);
        assertTrue(r.contains("@#DJULIAN@ 20 DEC 1700"), "the date is shown as written: " + r);
    }

    @Test
    void sameDateKeepsFileOrder() {
        var r = run("show /people/I2");
        assertTrue(r.indexOf("1910, first") < r.indexOf("1910, second"), r);
    }

    @Test
    void rawAndTheFileKeepTheirOwnOrder() {
        var r = run("show -r");
        assertTrue(r.indexOf("1 BURI") < r.indexOf("1 BIRT"), r);
    }
}
