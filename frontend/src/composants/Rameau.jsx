// Rameau d'olivier dessiné en SVG (accueil, connexion) : les olives mûrissent le long de la branche,
// du vert au noir, comme la maturité suivie par OliveConnect (vert pâle -> olive foncé sur la carte).

export const MATURATION = ['#b7c45f', '#98a83c', '#7d6a3a', '#5d3a4c', '#2c2128'];

function point(t) {
  // Courbe de Bézier cubique de la tige (repère 480 × 360)
  const p = [[18, 330], [150, 270], [250, 210], [462, 52]];
  const u = 1 - t;
  const x = u ** 3 * p[0][0] + 3 * u * u * t * p[1][0] + 3 * u * t * t * p[2][0] + t ** 3 * p[3][0];
  const y = u ** 3 * p[0][1] + 3 * u * u * t * p[1][1] + 3 * u * t * t * p[2][1] + t ** 3 * p[3][1];
  return [x, y];
}

const FEUILLES = [
  [0.08, -38, 1], [0.16, 40, 0.92], [0.27, -32, 1.05], [0.36, 46, 0.95], [0.47, -40, 1.1],
  [0.56, 36, 0.9], [0.66, -30, 1], [0.75, 44, 0.85], [0.84, -36, 0.9], [0.93, 30, 0.75],
];
const OLIVES = [0.21, 0.41, 0.6, 0.78, 0.95];

export default function Rameau({ className, titre = 'Rameau d’olivier' }) {
  return (
    <svg className={className} viewBox="0 0 480 360" role="img" aria-label={titre}>
      <path d="M18 330C150 270 250 210 462 52" fill="none" stroke="var(--rameau-tige)" strokeWidth="5" strokeLinecap="round" />
      {FEUILLES.map(([t, angle, e], i) => {
        const [x, y] = point(t);
        const base = -33; // inclinaison de la tige
        return (
          <g key={`f${i}`} transform={`translate(${x} ${y}) rotate(${base + angle}) scale(${e})`}>
            <path d="M0 0C18-11 52-11 78 0 52 11 18 11 0 0Z" fill={i % 2 ? 'var(--rameau-feuille)' : 'var(--rameau-feuille-2)'} />
            <path d="M4 0H70" stroke="var(--rameau-nervure)" strokeWidth="1.2" opacity=".55" />
          </g>
        );
      })}
      {OLIVES.map((t, i) => {
        const [x, y] = point(t);
        const cy = y + 34;
        return (
          <g key={`o${i}`} className="rameau-olive" style={{ '--i': i }}>
            <path d={`M${x} ${y + 2}q3 8 1 15`} stroke="var(--rameau-tige)" strokeWidth="2" fill="none" />
            <ellipse cx={x + 1} cy={cy} rx="14" ry="19" fill={MATURATION[i]} />
            <ellipse cx={x - 4} cy={cy - 7} rx="3.5" ry="6" fill="#fff" opacity=".28" />
          </g>
        );
      })}
    </svg>
  );
}

/** Petite olive seule (étapes du parcours, puces). */
export function Olive({ couleur, taille = 22 }) {
  return (
    <svg width={taille} height={taille * 1.25} viewBox="0 0 20 25" aria-hidden="true" className="olive">
      <path d="M10 1q2 3 1 6" stroke="var(--rameau-tige)" strokeWidth="1.5" fill="none" />
      <ellipse cx="10" cy="15" rx="8" ry="9.5" fill={couleur} />
      <ellipse cx="7.3" cy="11.5" rx="2" ry="3.2" fill="#fff" opacity=".3" />
    </svg>
  );
}
