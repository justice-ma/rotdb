import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import TopBar from "./TopBar";

const html = renderToStaticMarkup(<TopBar />);

function buttonHtml(name: string) {
  return html.match(new RegExp(`<button[^>]*>${name}</button>`))?.[0];
}

describe("TopBar", () => {
  it("names the site", () => {
    expect(html).toContain("<h1>ROTDB</h1>");
  });

  it("marks Damage as the open page", () => {
    expect(buttonHtml("Damage")).toContain('aria-current="page"');
    expect(buttonHtml("Rotations")).not.toContain("aria-current");
  });

  it("doesn't let Rotations be used yet", () => {
    expect(buttonHtml("Rotations")).toContain('disabled=""');
    expect(buttonHtml("Damage")).not.toContain("disabled");
  });
});
