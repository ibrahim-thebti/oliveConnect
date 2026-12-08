package tn.oliveconnect.xml;

import java.time.LocalDate;

import jakarta.xml.bind.annotation.adapters.XmlAdapter;

/** xs:date &lt;-&gt; LocalDate (liaison JAXB globale des classes générées). */
public class AdaptateurDate extends XmlAdapter<String, LocalDate> {

    @Override
    public LocalDate unmarshal(String v) {
        return v == null ? null : LocalDate.parse(v.trim().substring(0, 10));
    }

    @Override
    public String marshal(LocalDate v) {
        return v == null ? null : v.toString();
    }
}
