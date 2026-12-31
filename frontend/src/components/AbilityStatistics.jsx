import "../style/abilityStatistics.css";
import {
  Gauge,
  ArrowDownToLine,
  ArrowUpToLine,
  Swords,
  Sparkles,
  BarChart3,
} from "lucide-react";

import { Bar } from "react-chartjs-2";
import {
  Chart as ChartJs,
  CategoryScale,
  LinearScale,
  BarElement,
  Title,
  Tooltip,
  Legend,
} from "chart.js";
import { useEffect, useMemo, useState } from "react";

ChartJs.register(
  CategoryScale,
  LinearScale,
  BarElement,
  Title,
  Tooltip,
  Legend,
);

const CRIT_MODE = {
  DEFAULT: "default",
  CRIT: "crit",
  NON_CRIT: "nonCrit",
};

function StatTitle({ icon: Icon, children }) {
  return (
    <div className="stat-title">
      <Icon className="stat-icon" />
      <span>{children}</span>
    </div>
  );
}

function getMetricValue(hit, metric, critMode) {
  if (critMode === CRIT_MODE.CRIT) {
    if (metric === "min") return hit.hitMinCrit ?? 0;
    if (metric === "max") return hit.hitMaxCrit ?? 0;
    return hit.hitAvgCrit ?? 0;
  }

  if (critMode === CRIT_MODE.NON_CRIT) {
    if (metric === "min") return hit.hitMinNonCrit ?? 0;
    if (metric === "max") return hit.hitMaxNonCrit ?? 0;
    return hit.hitAvgNonCrit ?? 0;
  }

  if (metric === "min") return hit.hitMinDamage ?? 0;
  if (metric === "max") return hit.hitMaxDamage ?? 0;
  return hit.hitAvgDamage ?? 0;
}

function isProcHit(hitType) {
  return (
    hitType === "PERFECTEQUILIBRIUM" ||
    hitType === "SPLITSOUL" ||
    hitType === "INSTABILITY" ||
    hitType === "DRAGONFIRE" ||
    hitType === "SPLINTERING" ||
    hitType == "INFERNO_OF_ZAMORAK"
  );
}

function buildStackedGroups(hits, hitsWithoutBoltProcs, metric, critMode) {
  const groups = [];
  const plainHits = (hitsWithoutBoltProcs ?? []).filter(
    (hit) => !isProcHit(hit.hitType),
  );

  for (const hit of hits) {
    const type = hit.hitType ?? "BASE";

    const value = getMetricValue(hit, metric, critMode);

    if (!isProcHit(type)) {
      // Most bolts raise the hit itself, so their share is what's left after taking off the hit without a proc
      const plainHit = plainHits.shift();
      const bolt = plainHit
        ? Math.max(0, value - getMetricValue(plainHit, metric, critMode))
        : 0;

      groups.push({
        label: `Hit ${groups.length + 1}`,
        base: value - bolt,
        bolt,
        bolg: 0,
        splitSoul: 0,
        instability: 0,
        splintering: 0,
        infernoOfZamorak: 0,
        sourceHits: [hit],
      });
      continue;
    }

    const currentGroup = groups[groups.length - 1];

    if (!currentGroup) {
      groups.push({
        label: `Hit ${groups.length + 1}`,
        base: 0,
        bolt: type === "DRAGONFIRE" ? value : 0,
        bolg: type === "PERFECTEQUILIBRIUM" ? value : 0,
        splitSoul: type === "SPLITSOUL" ? value : 0,
        instability: type === "INSTABILITY" ? value : 0,
        splintering: type === "SPLINTERING" ? value : 0,
        infernoOfZamorak: type === "INFERNO_OF_ZAMORAK" ? value : 0,
        sourceHits: [hit],
      });
      continue;
    }

    if (type === "PERFECTEQUILIBRIUM") {
      currentGroup.bolg += value;
    } else if (type === "SPLITSOUL") {
      currentGroup.splitSoul += value;
    } else if (type === "INSTABILITY") {
      currentGroup.instability += value;
    } else if (type === "SPLINTERING") {
      currentGroup.splintering += value;
    } else if (type === "DRAGONFIRE") {
      currentGroup.bolt += value;
    } else if (type === "INFERNO_OF_ZAMORAK") {
      currentGroup.infernoOfZamorak += value;
    }

    currentGroup.sourceHits.push(hit);
  }

  return groups;
}

export default function AbilityStatistics({
  calculationResults,
  selectedAbility,
}) {
  const [isTouchLayout, setIsTouchLayout] = useState(window.innerWidth <= 1200);
  const [metric, setMetric] = useState("avg");
  const [critMode, setCritMode] = useState(CRIT_MODE.DEFAULT);

  useEffect(() => {
    function handleResize() {
      setIsTouchLayout(window.innerWidth <= 1200);
    }

    window.addEventListener("resize", handleResize);
    return () => window.removeEventListener("resize", handleResize);
  }, []);

  const hits = calculationResults?.hit ?? [];
  const hitsWithoutBoltProcs = calculationResults?.hitsWithoutBoltProcs;
  const boltName = calculationResults?.boltName;

  const groupedHits = useMemo(
    () => buildStackedGroups(hits, hitsWithoutBoltProcs, metric, critMode),
    [hits, hitsWithoutBoltProcs, metric, critMode],
  );

  const labels = useMemo(
    () =>
      groupedHits.map((group) => {
        return group.label;
      }),
    [groupedHits, critMode],
  );

  const barChartData = useMemo(() => {
    const allDatasets = [
      {
        label: "Base Hit",
        data: groupedHits.map((group) => group.base),
        borderWidth: 1,
        backgroundColor: "rgba(63, 185, 233, 0.30)",
        borderColor: "rgba(63, 185, 233, 0.90)",
        borderRadius: 4,
        maxBarThickness: 28,
        stack: "damage",
      },
      {
        label: `${boltName} Proc`,
        data: groupedHits.map((group) => group.bolt),
        borderWidth: 1,
        backgroundColor: "rgba(250, 204, 21, 0.35)",
        borderColor: "rgba(250, 204, 21, 0.95)",
        borderRadius: 4,
        maxBarThickness: 28,
        stack: "damage",
      },
      {
        label: "BOLG Proc",
        data: groupedHits.map((group) => group.bolg),
        borderWidth: 1,
        backgroundColor: "rgba(144, 244, 114, 0.35)",
        borderColor: "rgba(144, 244, 114, 0.95)",
        borderRadius: 4,
        maxBarThickness: 28,
        stack: "damage",
      },
      {
        label: "Split Soul",
        data: groupedHits.map((group) => group.splitSoul),
        borderWidth: 1,
        backgroundColor: "rgba(168, 85, 247, 0.35)",
        borderColor: "rgba(168, 85, 247, 0.95)",
        borderRadius: 4,
        maxBarThickness: 28,
        stack: "damage",
      },
      {
        label: "Instability",
        data: groupedHits.map((group) => group.instability),
        borderWidth: 1,
        backgroundColor: "rgba(244, 114, 182, 0.35)",
        borderColor: "rgba(244, 114, 182, 0.95)",
        borderRadius: 4,
        maxBarThickness: 28,
        stack: "damage",
      },
      {
        label: "Splintering Arrows",
        data: groupedHits.map((group) => group.splintering),
        borderWidth: 1,
        backgroundColor: "rgba(251, 146, 60, 0.35)",
        borderColor: "rgba(251, 146, 60, 0.95)",
        borderRadius: 4,
        maxBarThickness: 28,
        stack: "damage",
      },
      {
        label: "Inferno of Zamorak",
        data: groupedHits.map((group) => group.infernoOfZamorak),
        borderWidth: 1,
        backgroundColor: "rgba(197, 59, 59, 0.35)",
        borderColor: "rgba(197, 59, 59, 0.95)",
        borderRadius: 4,
        maxBarThickness: 28,
        stack: "damage",
      },
    ];

    const datasets = allDatasets.filter((dataset) =>
      dataset.data.some((value) => value > 0),
    );

    return {
      labels,
      datasets,
    };
  }, [labels, groupedHits, boltName]);

  const baseChartOptions = {
    responsive: true,
    maintainAspectRatio: false,
    interaction: {
      mode: "nearest",
      intersect: true,
    },
    plugins: {
      legend: {
        display: false,
      },
      tooltip: {
        mode: "nearest",
        intersect: true,
        position: "nearest",
        yAlign: "center",
        xAlign: "center",
        callbacks: {
          title: (tooltipItems) => {
            const item = tooltipItems?.[0];
            if (!item) return "";
            return groupedHits[item.dataIndex]?.label ?? "";
          },
          label: (context) => {
            const label = context.dataset.label ?? "";
            const value = context.parsed.y ?? 0;
            return `${label}: ${value}`;
          },
          afterTitle: () => {
            if (critMode === CRIT_MODE.CRIT) return "Forced Crit";
            if (critMode === CRIT_MODE.NON_CRIT) return "Forced Non-Crit";
            return "Default";
          },
        },
      },
    },
    scales: {
      x: {
        stacked: true,
        grid: { color: "hsl(0 0% 30%)" },
        ticks: { color: "hsl(0 0% 95%)" },
        border: { color: "hsl(0 0% 30%)" },
      },
      y: {
        stacked: true,
        grid: { color: "hsl(0 0% 30%)" },
        ticks: { color: "hsl(0 0% 95%)" },
        border: { color: "hsl(0 0% 30%)" },
        beginAtZero: true,
      },
    },
  };

  const inlineChartData = useMemo(
    () => ({
      ...barChartData,
      datasets: barChartData.datasets.map((ds) => ({
        ...ds,
        barThickness: 10,
        maxBarThickness: 10,
      })),
    }),
    [barChartData],
  );

  const inlineOptions = {
    ...baseChartOptions,
    interaction: {
      mode: undefined,
    },
    plugins: {
      ...baseChartOptions.plugins,
      tooltip: {
        enabled: false,
      },
    },
  };

  const overlayOptions = {
    ...baseChartOptions,
    plugins: {
      ...baseChartOptions.plugins,
      legend: {
        ...baseChartOptions.plugins.legend,
        labels: {
          boxWidth: 16,
          padding: 18,
          font: {
            size: 13,
          },
        },
      },
      tooltip: {
        ...baseChartOptions.plugins.tooltip,
        titleFont: {
          size: 14,
        },
        bodyFont: {
          size: 13,
        },
        padding: 12,
      },
    },
    scales: {
      x: {
        ...baseChartOptions.scales.x,
        ticks: {
          ...baseChartOptions.scales.x.ticks,
          font: {
            size: 12,
          },
        },
      },
      y: {
        ...baseChartOptions.scales.y,
        ticks: {
          ...baseChartOptions.scales.y.ticks,
          font: {
            size: 12,
          },
        },
      },
    },
  };

  if (!selectedAbility) {
    return (
      <div className="detailed-ability-container">
        <h2 className="ability-header">Select an ability</h2>
        <p className="subtext">Pick an ability to see detailed stats.</p>
      </div>
    );
  }

  return (
    <div className="detailed-ability-container">
      <div>
        <h2 className="ability-header">{selectedAbility.name}</h2>
      </div>

      <div className="damage-card average-card">
        <div className="damage-head">
          <StatTitle icon={Gauge}>Overall Average Damage</StatTitle>
        </div>
        <p className="damage-result">
          {calculationResults?.totalAvgDamage?.toLocaleString("en-us")}
        </p>
        <p className="subtext">Expected damage per ability</p>
      </div>

      <div className="stats-grid">
        <div className="damage-card mini">
          <div className="damage-head">
            <StatTitle icon={ArrowDownToLine}>Average Min</StatTitle>
          </div>
          <p className="damage-result-small">
            {calculationResults?.totalMinDamage?.toLocaleString("en-us")}
          </p>
          <p className="subtext">Crit weighted</p>
        </div>

        <div className="damage-card mini">
          <div className="damage-head">
            <StatTitle icon={ArrowUpToLine}>Average Max</StatTitle>
          </div>
          <p className="damage-result-small">
            {calculationResults?.totalMaxDamage?.toLocaleString("en-us")}
          </p>
          <p className="subtext">Crit weighted</p>
        </div>
      </div>

      <div className="damage-card">
        <div className="damage-head">
          <StatTitle icon={Swords}>Non-Critical Strike Damage</StatTitle>
        </div>
        <div className="crit-damages">
          <div>
            <p className="subtext">Minimum</p>
            <p className="damage-result-small">
              {calculationResults?.totalMinNonCrit?.toLocaleString("en-us")}
            </p>
          </div>
          <div>
            <p className="subtext">Maximum</p>
            <p className="damage-result-small">
              {calculationResults?.totalMaxNonCrit?.toLocaleString("en-us")}
            </p>
          </div>
        </div>
      </div>

      <div className="damage-card crit-card">
        <div className="damage-head">
          <StatTitle icon={Sparkles}>Critical Strike Damage</StatTitle>
        </div>
        <div className="crit-damages">
          <div>
            <p className="subtext">Minimum</p>
            <p className="damage-result-small">
              {calculationResults?.totalMinCrit?.toLocaleString("en-us")}
            </p>
          </div>
          <div>
            <p className="subtext">Maximum</p>
            <p className="damage-result-small">
              {calculationResults?.totalMaxCrit?.toLocaleString("en-us")}
            </p>
          </div>
        </div>
      </div>

      <div className="damage-card chart-card">
        <div className="chart-header">
          <StatTitle icon={BarChart3}>Hits</StatTitle>
        </div>

        <div className="chart-toolbar">
          <div className="crit-mode-toggle">
            <button
              type="button"
              className={`crit-mode-button ${
                critMode === CRIT_MODE.DEFAULT ? "active" : ""
              }`}
              onClick={() => setCritMode(CRIT_MODE.DEFAULT)}
            >
              Default
            </button>

            <button
              type="button"
              className={`crit-mode-button ${
                critMode === CRIT_MODE.CRIT ? "active" : ""
              }`}
              onClick={() => setCritMode(CRIT_MODE.CRIT)}
            >
              Crit
            </button>

            <button
              type="button"
              className={`crit-mode-button ${
                critMode === CRIT_MODE.NON_CRIT ? "active" : ""
              }`}
              onClick={() => setCritMode(CRIT_MODE.NON_CRIT)}
            >
              Non-Crit
            </button>
          </div>

          <select
            className="metric-select"
            value={metric}
            onChange={(e) => setMetric(e.target.value)}
          >
            <option value="min">Min</option>
            <option value="avg">Avg</option>
            <option value="max">Max</option>
          </select>
        </div>

        <div className="chart-hover-zone">
          <div className="chart-inline">
            <Bar
              options={isTouchLayout ? overlayOptions : inlineOptions}
              data={isTouchLayout ? barChartData : inlineChartData}
              className="chart"
            />
          </div>

          {!isTouchLayout ? (
            <div className="chart-overlay">
              <div className="chart-overlay-inner">
                <Bar options={overlayOptions} data={barChartData} />
              </div>
            </div>
          ) : null}
        </div>
      </div>
    </div>
  );
}
