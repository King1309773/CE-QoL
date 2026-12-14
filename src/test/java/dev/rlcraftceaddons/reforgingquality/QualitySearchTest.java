package dev.rlcraftceaddons.reforgingquality;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class QualitySearchTest {
    @Test public void findsVisibleNamesAndAttributesWithoutFormattingCodes() {
        String index = QualitySearch.index("§6Legen§edary", Arrays.asList("§a+15% Attack Speed", "+1 Reach"));
        assertTrue(index.contains(QualitySearch.query("  LEGEND  ")));
        assertTrue(index.contains(QualitySearch.query("attack sp")));
        assertFalse(index.contains(QualitySearch.query("attack damage")));
    }

    @Test public void findsAttackSpeedByFullNamePartialNameOrAbbreviation() {
        String index = QualitySearch.index("传奇", Arrays.asList("§a+15% 攻击速度"));
        for (String term : Arrays.asList("传奇", "攻击", "攻击速度", "攻速")) {
            assertTrue(term, index.contains(QualitySearch.query(term)));
        }
        assertFalse(QualitySearch.index("坚硬", Arrays.asList("+1 移动速度")).contains("攻速"));
    }
}
