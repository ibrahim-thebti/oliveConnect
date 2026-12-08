package tn.oliveconnect.xml;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

import jakarta.xml.bind.annotation.adapters.XmlAdapter;

/** xs:dateTime &lt;-&gt; LocalDateTime, à la seconde (un décalage horaire éventuel est ignoré). */
public class AdaptateurDateHeure extends XmlAdapter<String, LocalDateTime> {

    @Override
    public LocalDateTime unmarshal(String v) {
        if (v == null) {
            return null;
        }
        String t = v.trim();
        if (t.endsWith("Z") || t.matches(".*[+-][0-9][0-9]:[0-9][0-9]$")) {
            return OffsetDateTime.parse(t).toLocalDateTime();
        }
        return LocalDateTime.parse(t);
    }

    @Override
    public String marshal(LocalDateTime v) {
        return v == null ? null : v.truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
}
