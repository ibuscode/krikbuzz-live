import { Radio, Target, Trophy, MessageCircle, Sparkles } from "lucide-react";

const ICONS = {
  feed: Radio,
  predict: Target,
  board: Trophy,
  chat: MessageCircle,
  ask: Sparkles,
};

export default function Tabs({ tabs, active, onChange }) {
  const onKeyDown = (e, index) => {
    let next = null;
    if (e.key === "ArrowRight") next = (index + 1) % tabs.length;
    else if (e.key === "ArrowLeft") next = (index - 1 + tabs.length) % tabs.length;
    else if (e.key === "Home") next = 0;
    else if (e.key === "End") next = tabs.length - 1;

    if (next !== null) {
      e.preventDefault();
      onChange(tabs[next].id);
      document.getElementById(`tab-${tabs[next].id}`)?.focus();
    }
  };

  return (
    <nav role="tablist" aria-label="Match sections" className="tabbar">
      {tabs.map((tab, index) => {
        const selected = active === tab.id;
        const Icon = ICONS[tab.id] ?? Radio;
        return (
          <button
            key={tab.id}
            type="button"
            role="tab"
            id={`tab-${tab.id}`}
            aria-selected={selected}
            aria-controls={`panel-${tab.id}`}
            tabIndex={selected ? 0 : -1}
            className="tab-btn"
            onClick={() => onChange(tab.id)}
            onKeyDown={(e) => onKeyDown(e, index)}
          >
            <Icon size={21} aria-hidden="true" />
            <span>{tab.label}</span>
          </button>
        );
      })}
    </nav>
  );
}
