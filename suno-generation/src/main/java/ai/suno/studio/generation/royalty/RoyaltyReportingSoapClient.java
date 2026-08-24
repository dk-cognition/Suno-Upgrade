package ai.suno.studio.generation.royalty;

import java.net.URL;
import java.util.Iterator;
import java.util.List;

import javax.xml.namespace.QName;
import jakarta.xml.soap.MessageFactory;
import jakarta.xml.soap.SOAPBody;
import jakarta.xml.soap.SOAPBodyElement;
import jakarta.xml.soap.SOAPConnection;
import jakarta.xml.soap.SOAPConnectionFactory;
import jakarta.xml.soap.SOAPElement;
import jakarta.xml.soap.SOAPEnvelope;
import jakarta.xml.soap.SOAPException;
import jakarta.xml.soap.SOAPMessage;

import org.apache.log4j.Logger;

import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.domain.RoyaltyLine;

/**
 * Submits daily royalty statements to the collecting society's SOAP gateway.
 *
 * <p>The partner has published the same WSDL since 2011 and will not accept a
 * REST payload, so statements are assembled as SAAJ messages and posted with a
 * plain {@link SOAPConnection}.</p>
 */
public class RoyaltyReportingSoapClient {

    private static final Logger LOG = Logger.getLogger(RoyaltyReportingSoapClient.class);

    public static final String NAMESPACE = "http://royalties.example.com/reporting/v3";
    public static final String PREFIX = "rr";

    private final String endpoint;

    public RoyaltyReportingSoapClient(String endpoint) {
        this.endpoint = endpoint;
    }

    /** Builds the {@code submitStatement} request for one accounting day. */
    public SOAPMessage buildStatementRequest(java.util.Date accountingDay, List<RoyaltyLine> lines)
            throws SOAPException {
        SOAPMessage message = MessageFactory.newInstance().createMessage();
        SOAPEnvelope envelope = message.getSOAPPart().getEnvelope();
        envelope.addNamespaceDeclaration(PREFIX, NAMESPACE);

        SOAPBody body = envelope.getBody();
        SOAPBodyElement request = body.addBodyElement(new QName(NAMESPACE, "submitStatement", PREFIX));
        request.addChildElement(new QName(NAMESPACE, "accountingDay", PREFIX))
                .addTextNode(LegacyDates.formatReportDate(accountingDay));
        request.addChildElement(new QName(NAMESPACE, "submittedAt", PREFIX))
                .addTextNode(LegacyDates.formatPartnerTimestamp(new java.util.Date()));

        SOAPElement statementLines = request.addChildElement(new QName(NAMESPACE, "lines", PREFIX));
        Iterator<RoyaltyLine> it = lines.iterator();
        while (it.hasNext()) {
            appendLine(statementLines, it.next());
        }

        message.getMimeHeaders().addHeader("SOAPAction", NAMESPACE + "/submitStatement");
        message.saveChanges();
        return message;
    }

    private void appendLine(SOAPElement parent, RoyaltyLine line) throws SOAPException {
        SOAPElement element = parent.addChildElement(new QName(NAMESPACE, "line", PREFIX));
        element.addChildElement(new QName(NAMESPACE, "artistHandle", PREFIX))
                .addTextNode(line.getArtistHandle());
        element.addChildElement(new QName(NAMESPACE, "trackId", PREFIX))
                .addTextNode(line.getTrackPublicId());
        element.addChildElement(new QName(NAMESPACE, "monetizableStreams", PREFIX))
                .addTextNode(String.valueOf(line.getMonetizableStreams()));
        element.addChildElement(new QName(NAMESPACE, "grossAmount", PREFIX))
                .addTextNode(line.grossAmount().toPlainString());
        element.addChildElement(new QName(NAMESPACE, "artistAmount", PREFIX))
                .addTextNode(line.artistAmount().toPlainString());
    }

    /**
     * Posts the statement and returns the partner's acknowledgement id.
     *
     * @throws IllegalStateException when the gateway replies with a SOAP fault
     */
    public String submit(java.util.Date accountingDay, List<RoyaltyLine> lines) {
        SOAPConnection connection = null;
        try {
            SOAPMessage request = buildStatementRequest(accountingDay, lines);
            connection = SOAPConnectionFactory.newInstance().createConnection();
            SOAPMessage response = connection.call(request, new URL(endpoint));
            if (response.getSOAPBody().hasFault()) {
                throw new IllegalStateException("royalty gateway fault: "
                        + response.getSOAPBody().getFault().getFaultString());
            }
            String acknowledgement = readAcknowledgement(response);
            LOG.info("submitted " + lines.size() + " royalty lines, ack " + acknowledgement);
            return acknowledgement;
        } catch (Exception e) {
            throw new IllegalStateException("cannot submit the royalty statement to " + endpoint, e);
        } finally {
            closeQuietly(connection);
        }
    }

    private String readAcknowledgement(SOAPMessage response) throws SOAPException {
        Iterator<?> elements = response.getSOAPBody()
                .getChildElements(new QName(NAMESPACE, "submitStatementResponse", PREFIX));
        if (!elements.hasNext()) {
            return null;
        }
        SOAPElement responseElement = (SOAPElement) elements.next();
        Iterator<?> ids = responseElement.getChildElements(new QName(NAMESPACE, "acknowledgementId", PREFIX));
        return ids.hasNext() ? ((SOAPElement) ids.next()).getValue() : null;
    }

    private void closeQuietly(SOAPConnection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SOAPException e) {
            LOG.debug("cannot close the SOAP connection", e);
        }
    }
}
