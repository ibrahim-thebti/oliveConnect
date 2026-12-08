import { describe, expect, it } from 'vitest';
import { NS, creerXml, elements, lireXml, texte } from './xml.js';

describe('échanges XML côté client', () => {
  it('construit une demande de connexion conforme à comptes.xsd et échappe les saisies', () => {
    const xml = creerXml('demandeConnexion', NS.comptes, { identifiant: 'agri01', motDePasse: 'a<b&"c' });
    const doc = lireXml(xml);
    expect(doc.documentElement.namespaceURI).toBe(NS.comptes);
    expect(doc.documentElement.localName).toBe('demandeConnexion');
    expect(texte(doc, NS.comptes, 'identifiant')).toBe('agri01');
    expect(texte(doc, NS.comptes, 'motDePasse')).toBe('a<b&"c');
    expect(xml).toContain('a&lt;b&amp;');
  });

  it('lit une erreur du serveur', () => {
    const doc = lireXml(
      '<erreur xmlns="http://oliveconnect.tn/commun"><message>Compte non actif</message>'
      + '<detail>a</detail><detail>b</detail></erreur>');
    expect(texte(doc, NS.commun, 'message')).toBe('Compte non actif');
    expect(elements(doc, NS.commun, 'detail')).toHaveLength(2);
  });

  it('refuse un document mal formé', () => {
    expect(() => lireXml('<pas-fini')).toThrow();
  });
});

describe('conversion des documents en objets', () => {
  it('lit les éléments répétés et les ressources (choix UneRessource)', async () => {
    const { objet, liste, ressourcesDe } = await import('./xml.js');
    const doc = lireXml('<ressources xmlns="http://oliveconnect.tn/ressources">'
      + '<benne><code>BN-01</code><disponible>true</disponible><capacite>3000</capacite></benne>'
      + '<materiel><code>MAT-F</code><disponible>true</disponible><type>FILET</type><quantiteStock>4</quantiteStock></materiel>'
      + '<benne><code>BN-02</code><disponible>false</disponible><capacite>5000</capacite></benne></ressources>');
    const o = objet(doc.documentElement);
    expect(liste(o.benne)).toHaveLength(2);
    const r = ressourcesDe(o);
    expect(r.map((x) => x.code)).toEqual(['BN-01', 'BN-02', 'MAT-F']);
    expect(r[2]).toMatchObject({ type: 'MATERIEL', typeMateriel: 'FILET' });
    expect(liste('')).toEqual([]);
  });

  it('respecte l\'ordre des champs et omet les champs vides', () => {
    const xml = creerXml('declarationRecolte', NS.collectes, {
      idVerger: 'v-1', type: 'PLANIFIEE', dateSouhaitee: '2026-12-20', quantiteEstimee: '100', motifUrgence: '',
    });
    expect(xml).toContain('<idVerger>v-1</idVerger><type>PLANIFIEE</type>');
    expect(xml).not.toContain('motifUrgence');
  });
});
