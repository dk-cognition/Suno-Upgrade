package ai.suno.studio.generation.royalty;

import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import jakarta.xml.soap.SOAPMessage;

import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.domain.LicenseTier;
import ai.suno.studio.domain.PlayEvent;
import ai.suno.studio.domain.RoyaltyLine;
import org.junit.Test;

public class RoyaltyReportingSoapClientTest {

    private final RoyaltyReportingSoapClient client =
            new RoyaltyReportingSoapClient("https://partner.royalties.example.com/ws/reporting");

    @Test
    public void buildsStatementEnvelope() throws Exception {
        Date day = LegacyDates.parsePartnerTimestamp("20180914T131500Z");

        RoyaltyLine line = new RoyaltyLine("nightcoder", "trk_1", LicenseTier.STUDIO);
        line.record(new PlayEvent("trk_1", 60, true, day));
        line.record(new PlayEvent("trk_1", 60, true, day));

        List<RoyaltyLine> lines = new ArrayList<RoyaltyLine>();
        lines.add(line);

        SOAPMessage message = client.buildStatementRequest(day, lines);
        String xml = asString(message);

        assertTrue(xml.contains("submitStatement"));
        assertTrue(xml.contains("2018-09-14"));
        assertTrue(xml.contains("nightcoder"));
        assertTrue(xml.contains("trk_1"));
        assertTrue(xml.contains("0.0084"));
        assertTrue(xml.contains(RoyaltyReportingSoapClient.NAMESPACE));
    }

    private static String asString(SOAPMessage message) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        message.writeTo(out);
        return out.toString("UTF-8");
    }
}
