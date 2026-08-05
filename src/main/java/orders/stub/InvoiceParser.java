package orders.stub;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.XMLConstants;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Разбор накладной. Формат плоский, поэтому хватает getElementsByTagName без XPath. */
public final class InvoiceParser {

    private InvoiceParser() {
    }

    public static Invoice parse(File file) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // накладная приходит из внешней системы: внешние сущности не разбираем
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

            DocumentBuilder builder = factory.newDocumentBuilder();
            Document document = builder.parse(file);
            document.getDocumentElement().normalize();

            List<Invoice.Line> lines = new ArrayList<>();
            NodeList nodes = document.getElementsByTagName("line");
            for (int i = 0; i < nodes.getLength(); i++) {
                Element line = (Element) nodes.item(i);
                lines.add(new Invoice.Line(
                        line.getAttribute("sku"),
                        Integer.parseInt(line.getAttribute("quantity"))));
            }

            return new Invoice(
                    text(document, "number"),
                    text(document, "orderNumber"),
                    text(document, "carrier"),
                    LocalDate.parse(text(document, "shippedOn")),
                    lines);
        } catch (Exception e) {
            throw new IllegalStateException("Не разобрали накладную " + file.getName(), e);
        }
    }

    private static String text(Document document, String tag) {
        NodeList nodes = document.getElementsByTagName(tag);
        if (nodes.getLength() == 0) {
            throw new IllegalStateException("В накладной нет тега <" + tag + ">");
        }
        return nodes.item(0).getTextContent().trim();
    }
}
