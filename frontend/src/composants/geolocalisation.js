// UC25 « Géolocaliser le verger » (cas inclus) : position GPS du téléphone proposée par le serveur ;
// sans GPS, position d'un verger de l'agriculteur ; sinon « Position GPS indisponible : placez le verger sur la carte ».
import { envoyer } from '../services/api.js';
import { NS } from '../services/xml.js';

function positionGps() {
  return new Promise((resolve) => {
    if (!navigator.geolocation) {
      resolve(null);
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (p) => resolve({ latitude: p.coords.latitude.toFixed(6), longitude: p.coords.longitude.toFixed(6) }),
      () => resolve(null),
      { enableHighAccuracy: true, timeout: 8000, maximumAge: 60000 },
    );
  });
}

/** Renvoie { latitude, longitude, source: 'GPS' | 'VERGER', idVerger?, nomVerger? }. */
export async function proposerPosition(idVerger) {
  const gps = await positionGps();
  return envoyer('POST', '/vergers/geolocalisation', 'demandePosition', NS.vergers, {
    latitude: gps?.latitude,
    longitude: gps?.longitude,
    idVerger,
  });
}
