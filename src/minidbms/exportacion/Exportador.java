package minidbms.exportacion;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.SchemaFactory;
import minidbms.metadata.Campo;
import minidbms.metadata.Metadata;
import minidbms.metadata.Valores;

// Exportación EN FLUJO: se escribe un registro a la vez, nunca se tiene el archivo completo en memoria.
// Dos formatos: JSON, y XML con un esquema XSD generado a partir de la metadata.
public class Exportador implements AutoCloseable {

    public enum Formato { JSON, XML }

    private final Formato formato;
    private final Metadata meta;
    private final BufferedWriter salida;
    private boolean primero = true;
    private long escritos = 0;

    public Exportador(Formato formato, Metadata meta, File destino) throws IOException {
        this.formato = formato;
        this.meta = meta;
        this.salida = Files.newBufferedWriter(destino.toPath(), StandardCharsets.UTF_8);
        if (formato == Formato.JSON) {
            salida.write("[\n");
        } else {
            salida.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<" + meta.nombre() + ">\n");
        }
    }

    public void escribir(Object[] valores) throws IOException {
        List<Campo> campos = meta.campos();
        if (formato == Formato.JSON) {
            salida.write(primero ? "  {" : ",\n  {");
            for (int i = 0; i < campos.size(); i++) {
                salida.write((i > 0 ? ", " : "") + "\"" + campos.get(i).nombre() + "\": " + json(valores[i]));
            }
            salida.write("}");
        } else {
            salida.write("  <registro>\n");
            for (int i = 0; i < campos.size(); i++) {
                if (valores[i] != null) {
                    String n = campos.get(i).nombre();
                    salida.write("    <" + n + ">" + xml(valores[i]) + "</" + n + ">\n");
                }
            }
            salida.write("  </registro>\n");
        }
        primero = false;
        escritos++;
    }

    public long escritos() {
        return escritos;
    }

    @Override
    public void close() throws IOException {
        salida.write(formato == Formato.JSON ? "\n]\n" : "</" + meta.nombre() + ">\n");
        salida.close();
    }

    private static String json(Object v) {
        if (v == null) {
            return "null";
        }
        if (v instanceof Long || v instanceof Double || v instanceof Boolean) {
            return v instanceof Double d ? Valores.aTexto(d) : v.toString();
        }
        String s = v instanceof LocalDate ? v.toString() : (String) v;
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
                }
            }
        }
        return b.append('"').toString();
    }

    private static String xml(Object v) {
        String s = v instanceof Boolean b ? b.toString() : (v instanceof Double d ? Valores.aTexto(d) : v.toString());
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ---------- ESQUEMA XSD ----------

    // El XSD sale de la metadata: un elemento por campo, con su tipo; los no obligatorios pueden faltar;
    // los textos llevan su longitud máxima.
    public static String generarXSD(Metadata meta) {
        StringBuilder s = new StringBuilder();
        s.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        s.append("<xs:schema xmlns:xs=\"http://www.w3.org/2001/XMLSchema\">\n");
        s.append("  <xs:element name=\"").append(meta.nombre()).append("\">\n");
        s.append("    <xs:complexType><xs:sequence>\n");
        s.append("      <xs:element name=\"registro\" minOccurs=\"0\" maxOccurs=\"unbounded\">\n");
        s.append("        <xs:complexType><xs:sequence>\n");
        for (Campo c : meta.campos()) {
            s.append("          <xs:element name=\"").append(c.nombre()).append("\"")
                    .append(c.obligatorio() ? "" : " minOccurs=\"0\"");
            switch (c.tipo()) {
                case ENTERO -> s.append(" type=\"xs:long\"/>\n");
                case DECIMAL -> s.append(" type=\"xs:double\"/>\n");
                case FECHA -> s.append(" type=\"xs:date\"/>\n");
                case BOOLEANO -> s.append(" type=\"xs:boolean\"/>\n");
                case TEXTO -> s.append(">\n            <xs:simpleType><xs:restriction base=\"xs:string\">")
                        .append("<xs:maxLength value=\"").append(c.longMax()).append("\"/>")
                        .append("</xs:restriction></xs:simpleType>\n          </xs:element>\n");
            }
        }
        s.append("        </xs:sequence></xs:complexType>\n");
        s.append("      </xs:element>\n");
        s.append("    </xs:sequence></xs:complexType>\n");
        s.append("  </xs:element>\n");
        s.append("</xs:schema>\n");
        return s.toString();
    }

    // Valida un XML exportado contra su XSD con el validador que trae Java. Devuelve null si es válido.
    public static String validarXML(File xml, String xsd) {
        try {
            SchemaFactory f = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            f.newSchema(new StreamSource(new StringReader(xsd))).newValidator()
                    .validate(new StreamSource(xml));
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }
}
