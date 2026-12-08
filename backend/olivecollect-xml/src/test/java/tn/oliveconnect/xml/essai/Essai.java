package tn.oliveconnect.xml.essai;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlRootElement;

/** Classe JAXB de test pour SerialiseurXML (les vraies classes métier sont générées dans olivecollect-api). */
@XmlRootElement(name = "essai", namespace = "urn:essai")
@XmlAccessorType(XmlAccessType.FIELD)
public class Essai {
    public String nom;
    public int quantite;
}
