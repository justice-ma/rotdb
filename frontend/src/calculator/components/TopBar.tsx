import "./TopBar.css";

export default function TopBar() {
  return (
    <header className="top-bar">
      <h1>ROTDB</h1>
      <nav className="modes" aria-label="Calculators">
        <button type="button" aria-current="page">
          Damage
        </button>
        <button type="button" disabled>
          Rotations
        </button>
      </nav>
    </header>
  );
}
