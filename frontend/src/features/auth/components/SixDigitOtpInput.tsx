import React, { useRef, useEffect, KeyboardEvent, ClipboardEvent, ChangeEvent } from 'react';

interface SixDigitOtpInputProps {
  value: string;
  onChange: (value: string) => void;
  onComplete?: (code: string) => void;
  disabled?: boolean;
  hasError?: boolean;
}

export const SixDigitOtpInput: React.FC<SixDigitOtpInputProps> = ({
  value,
  onChange,
  onComplete,
  disabled = false,
  hasError = false,
}) => {
  const inputsRef = useRef<(HTMLInputElement | null)[]>([]);
  const cleanValue = value.replace(/\D/g, '').slice(0, 6);
  const slots: string[] = Array.from({ length: 6 }, (_, i) => cleanValue[i] || '');

  useEffect(() => {
    const firstEmptyIndex = slots.findIndex((d) => !d);
    const targetIndex = firstEmptyIndex === -1 ? 0 : firstEmptyIndex;
    if (inputsRef.current[targetIndex] && !disabled) {
      inputsRef.current[targetIndex]?.focus();
    }
  }, []);

  const handleDigitChange = (index: number, e: ChangeEvent<HTMLInputElement>) => {
    const rawVal = e.target.value.replace(/\D/g, '');
    if (!rawVal) {
      const nextSlots = [...slots];
      nextSlots[index] = '';
      onChange(nextSlots.join(''));
      return;
    }

    if (rawVal.length > 1) {
      const chars = rawVal.split('');
      const nextSlots = [...slots];
      chars.forEach((ch, i) => {
        if (index + i < 6) {
          nextSlots[index + i] = ch;
        }
      });
      const nextVal = nextSlots.join('');
      onChange(nextVal);
      if (nextVal.length === 6 && onComplete) {
        onComplete(nextVal);
      }
      const nextFocus = Math.min(index + chars.length, 5);
      inputsRef.current[nextFocus]?.focus();
      return;
    }

    const nextSlots = [...slots];
    nextSlots[index] = rawVal.slice(-1);
    const nextVal = nextSlots.join('');
    onChange(nextVal);

    if (nextVal.length === 6 && onComplete) {
      onComplete(nextVal);
    } else if (index < 5) {
      inputsRef.current[index + 1]?.focus();
      inputsRef.current[index + 1]?.select();
    }
  };

  const handleKeyDown = (index: number, e: KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Backspace') {
      if (!slots[index] && index > 0) {
        e.preventDefault();
        const nextSlots = [...slots];
        nextSlots[index - 1] = '';
        onChange(nextSlots.join(''));
        inputsRef.current[index - 1]?.focus();
      }
    } else if (e.key === 'Enter') {
      e.preventDefault();
      const code = slots.join('');
      if (code.length === 6 && onComplete) {
        onComplete(code);
      }
    } else if (e.key === 'ArrowLeft' && index > 0) {
      e.preventDefault();
      inputsRef.current[index - 1]?.focus();
      inputsRef.current[index - 1]?.select();
    } else if (e.key === 'ArrowRight' && index < 5) {
      e.preventDefault();
      inputsRef.current[index + 1]?.focus();
      inputsRef.current[index + 1]?.select();
    }
  };

  const handlePaste = (e: ClipboardEvent<HTMLInputElement>) => {
    e.preventDefault();
    const pasteData = e.clipboardData.getData('text');
    const numericPaste = pasteData.replace(/\D/g, '').slice(0, 6);
    if (!numericPaste) return;

    onChange(numericPaste);
    if (numericPaste.length === 6 && onComplete) {
      onComplete(numericPaste);
    }
    const targetFocus = Math.min(numericPaste.length, 5);
    inputsRef.current[targetFocus]?.focus();
  };

  return (
    <div
      role="group"
      aria-label="6-digit verification code input"
      className="flex items-center justify-center gap-1.5 sm:gap-2 my-3 max-w-full"
    >
      {[0, 1, 2, 3, 4, 5].map((index) => {
        const val = slots[index] || '';
        const isCurrentActive = slots.filter(Boolean).length === index;

        return (
          <React.Fragment key={index}>
            {index === 3 && (
              <span
                className="w-2 sm:w-2.5 h-0.5 bg-slate-300 rounded-full select-none mx-0.5 shrink-0"
                aria-hidden="true"
              />
            )}
            <input
              ref={(el) => {
                inputsRef.current[index] = el;
              }}
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              pattern="[0-9]*"
              maxLength={1}
              value={val}
              onChange={(e) => handleDigitChange(index, e)}
              onKeyDown={(e) => handleKeyDown(index, e)}
              onPaste={handlePaste}
              disabled={disabled}
              aria-label={`Digit ${index + 1} of 6`}
              className={`w-10 h-13 sm:w-12 sm:h-14 text-center font-mono text-xl sm:text-2xl font-bold rounded-xl border-2 transition-all duration-150 select-all shrink-0 shadow-2xs ${
                hasError
                  ? 'border-red-500 bg-red-50/60 text-red-900 focus:border-red-600 focus:ring-4 focus:ring-red-600/10'
                  : isCurrentActive
                  ? 'border-blue-600 bg-white text-slate-900 ring-4 ring-blue-600/15'
                  : val
                  ? 'border-slate-400 bg-white text-slate-900'
                  : 'border-slate-200 bg-slate-50/50 text-slate-900 hover:border-slate-300 hover:bg-white'
              } focus:border-blue-600 focus:ring-4 focus:ring-blue-600/15 focus:outline-none focus:bg-white disabled:bg-slate-100 disabled:text-slate-400 disabled:border-slate-200 disabled:cursor-not-allowed`}
            />
          </React.Fragment>
        );
      })}
    </div>
  );
};
