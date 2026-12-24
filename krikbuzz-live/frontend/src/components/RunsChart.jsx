import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, Cell } from "recharts";

function ChartTooltip({ active, payload, label }) {
  if (!active || !payload?.length) return null;
  const row = payload[0].payload;
  return (
    <div className="runs-chart-tooltip">
      <div>Over {label}</div>
      <div>
        {row.runs} run{row.runs === 1 ? "" : "s"}
        {row.wickets > 0 ? ` · ${row.wickets} W` : ""}
      </div>
    </div>
  );
}

export default function RunsChart({ data = [] }) {
  if (data.length === 0) {
    return (
      <div className="runs-chart-empty">
        Runs per over will appear as balls are bowled.
      </div>
    );
  }

  return (
    <figure className="runs-chart-wrap" aria-label="Runs scored in each over">
      <ResponsiveContainer width="100%" height={156}>
        <BarChart data={data} margin={{ top: 8, right: 6, left: -24, bottom: 0 }}>
          <XAxis
            dataKey="over"
            tick={{ fill: "var(--muted)", fontSize: 12 }}
            axisLine={{ stroke: "var(--line)" }}
            tickLine={false}
          />
          <YAxis
            allowDecimals={false}
            tick={{ fill: "var(--muted)", fontSize: 11 }}
            axisLine={false}
            tickLine={false}
          />
          <Tooltip content={<ChartTooltip />} cursor={{ fill: "var(--accent-soft)", opacity: 0.45 }} />
          <Bar dataKey="runs" radius={[5, 5, 0, 0]} maxBarSize={36}>
            {data.map((entry) => (
              <Cell
                key={entry.over}
                fill={
                  entry.wickets > 0
                    ? "var(--wicket)"
                    : entry.runs >= 11
                    ? "var(--six)"
                    : "var(--accent)"
                }
              />
            ))}
          </Bar>
        </BarChart>
      </ResponsiveContainer>
      <figcaption className="visually-hidden">
        {data.map((d) => `Over ${d.over}: ${d.runs} runs${d.wickets ? `, ${d.wickets} wicket` : ""}`).join(". ")}
      </figcaption>
    </figure>
  );
}
