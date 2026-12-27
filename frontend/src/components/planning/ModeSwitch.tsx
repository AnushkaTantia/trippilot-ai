export type PlanMode = 'form' | 'chat'

interface ModeSwitchProps {
  mode: PlanMode | null
  onChange: (mode: PlanMode) => void
}

/** Plan with the form or by talking to the AI. */
function ModeSwitch({ mode, onChange }: ModeSwitchProps) {
  return (
    <div className="mb-6 grid grid-cols-2 gap-1 rounded-xl bg-slate-100 p-1">
      {(['form', 'chat'] as const).map((name) => (
        <button
          key={name}
          type="button"
          aria-pressed={mode === name}
          onClick={() => onChange(name)}
          className={`min-h-11 rounded-lg px-3 text-base font-semibold ${
            mode === name
              ? 'bg-white text-brand-800 shadow-sm'
              : 'text-slate-600 hover:text-slate-900'
          }`}
        >
          {name === 'chat' ? 'Chat with AI' : 'Fill in a form'}
        </button>
      ))}
    </div>
  )
}

export default ModeSwitch
