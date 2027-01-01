import TopBar from "./components/TopBar";

export default function App() {
  return (
    <>
      <TopBar />
      <main>
        <p>
          The new calculator is being built here. Until it&apos;s ready, use the{" "}
          <a href="/">current calculator</a>.
        </p>
      </main>
    </>
  );
}
