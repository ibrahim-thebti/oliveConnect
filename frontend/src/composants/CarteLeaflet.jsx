// Carte interactive (E02, E06, E09, E14) : fond OpenStreetMap avec Leaflet.
// Si la carte ne peut pas s'afficher (bibliothèque, réseau), onIndisponible() est appelé : l'écran affiche
// alors la liste (« Carte indisponible : affichage en liste », maquette E02).
import { useEffect, useRef } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';

const CENTRE_SFAX = [34.74, 10.76];

/**
 * points : [{ id, latitude, longitude, couleur, titre, contour }] ; onSelection(id) au clic.
 * repere : { latitude, longitude } déplaçable -> onDeplacer(lat, lon) (position proposée, UC25).
 */
export default function CarteLeaflet({ points = [], onSelection, repere, onDeplacer, onIndisponible, hauteur = 360 }) {
  const conteneur = useRef(null);
  const carte = useRef(null);
  const couche = useRef(null);
  const marqueur = useRef(null);
  const rappels = useRef({});
  rappels.current = { onSelection, onDeplacer, onIndisponible };

  useEffect(() => {
    try {
      const c = L.map(conteneur.current, { center: CENTRE_SFAX, zoom: 10 });
      let signale = false;
      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 18,
        attribution: '&copy; contributeurs OpenStreetMap',
      }).on('tileerror', () => {
        if (!signale) {
          signale = true;
          rappels.current.onIndisponible?.();
        }
      }).addTo(c);
      couche.current = L.layerGroup().addTo(c);
      c.on('click', (e) => rappels.current.onDeplacer?.(e.latlng.lat, e.latlng.lng));
      carte.current = c;
    } catch {
      rappels.current.onIndisponible?.();
    }
    return () => {
      carte.current?.remove();
      carte.current = null;
    };
  }, []);

  useEffect(() => {
    const c = carte.current;
    if (!c) return;
    couche.current.clearLayers();
    const limites = [];
    for (const p of points) {
      const lat = Number(p.latitude);
      const lon = Number(p.longitude);
      if (Number.isNaN(lat) || Number.isNaN(lon)) continue;
      limites.push([lat, lon]);
      L.circleMarker([lat, lon], {
        radius: 10,
        color: p.contour ?? '#1f2419',
        weight: p.contour ? 3 : 1,
        fillColor: p.couleur ?? '#556b2f',
        fillOpacity: 0.9,
      }).bindTooltip(p.titre ?? '').on('click', () => rappels.current.onSelection?.(p.id)).addTo(couche.current);
    }
    if (limites.length > 0 && !repere) c.fitBounds(limites, { padding: [30, 30], maxZoom: 13 });
  }, [points, repere]);

  useEffect(() => {
    const c = carte.current;
    if (!c) return;
    if (!repere || repere.latitude === '' || repere.longitude === '') {
      marqueur.current?.remove();
      marqueur.current = null;
      return;
    }
    const pos = [Number(repere.latitude), Number(repere.longitude)];
    if (Number.isNaN(pos[0]) || Number.isNaN(pos[1])) return;
    if (!marqueur.current) {
      marqueur.current = L.marker(pos, {
        draggable: Boolean(onDeplacer),
        icon: L.divIcon({ className: 'repere', html: '<span></span>', iconSize: [22, 22], iconAnchor: [11, 22] }),
      }).on('dragend', (e) => {
        const ll = e.target.getLatLng();
        rappels.current.onDeplacer?.(ll.lat, ll.lng);
      }).addTo(c);
      c.setView(pos, 13);
    } else {
      marqueur.current.setLatLng(pos);
    }
  }, [repere, onDeplacer]);

  return <div ref={conteneur} className="carte-leaflet" style={{ height: hauteur }} role="application"
              aria-label="Carte des vergers" />;
}
