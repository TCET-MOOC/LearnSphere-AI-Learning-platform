/**
 * Copy for `shared/components/ai-chatbot/ai-chatbot.component.ts` (W8-03). The assistant explains
 * topics; it does not state platform rules (points, credits, prices), so the copy does not promise them.
 */
export const AI_CHATBOT = {
  greeting: "Hi there! 👋 I'm your LearnSphere study assistant. Ask me to explain a topic from your course or the lecture you're watching.",
  suggestions: [
    'Explain the current topic simply',
    'Summarise what this lesson covers',
    'What should I revise before the quiz?',
  ],
  unavailable: "The assistant is unavailable right now. Your course page and your instructor's messages are the best place for help until it is back.",
} as const;
