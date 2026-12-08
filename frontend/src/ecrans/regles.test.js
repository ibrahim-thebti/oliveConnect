import { describe, expect, it } from 'vitest';
import { controlerInscription } from './public/Inscription.jsx';
import { controlerVerger } from './agriculteur/FicheVerger.jsx';
import { controlerDeclaration } from './agriculteur/DeclarerRecolte.jsx';
import { ligneRapport } from './administration/Echanges.jsx';

describe('règles de validation des maquettes 1.4', () => {
  it('E03 : champs obligatoires et formats', () => {
    const e = controlerInscription({ nom: '', prenom: 'A', telephone: '12ab', email: 'x@', localite: 'Sfax' });
    expect(e).toEqual({ nom: 'Champ obligatoire', telephone: 'Format invalide', email: 'Format invalide' });
  });

  it('E06 : superficie et position', () => {
    const e = controlerVerger({ idAgriculteur: '', nom: 'V', superficie: '0', latitude: '', longitude: '', variete: ['C'], parcelle: [] }, false);
    expect(e.superficie).toBe('Superficie invalide');
    expect(e.position).toBe('Position GPS indisponible : placez le verger sur la carte');
  });

  it('E07 : motif d\'urgence et date', () => {
    const e = controlerDeclaration({ idVerger: 'v', type: 'URGENTE', dateSouhaitee: '2000-01-01', quantiteEstimee: '10', motifUrgence: ' ', niveauMaturite: '' });
    expect(e).toEqual({ dateSouhaitee: 'Date souhaitée invalide', motifUrgence: "Motif d'urgence obligatoire" });
  });

  it('E25 : ligne du rapport XSD', () => {
    expect(ligneRapport('Ligne 3, colonne 12 : valeur invalide')).toEqual({ ligne: '3', message: 'valeur invalide' });
    expect(ligneRapport('Source indisponible').ligne).toBe('—');
  });
});
