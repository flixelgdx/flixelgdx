# AI Guidelines: What is and isn't allowed, and how to use it to contribute

We welcome AI assistance with open arms. We believe that AI (if used correctly) is an incredibly powerful tool,
which can be an enhansive aid for development; however, we put emphasis on "assistance". While AI can be very
useful, it's not a replacement. You can't outsource to AI with a brain if you don't have one in the first place.

To ensure we have a stable codebase, we ask everyone to follow these simple rules when using AI in their workflow:

## Where AI *IS* allowed to be used

- **Using AI to write code**. Let's be honest: the raw code itself isn't what matters, it's the design and
  reasoning behind it, and this has always been true, both before and after AI came into our lives. We don't
  mind if you use AI to write your code, so long as it's reviewable and you can back your reasoning behind it.
  We judge the code itself, not how it was made.
- **Finding a fix for a bug**. Trust us, we know how hard it can be to find a tricky bug and not know where
  to look or how to find a fix for it — especially back in the day when the only place you could look were
  either toxic forums (*cough cough*) or unhelpful documentation. AI has made this process a **lot** easier.
  As stated before, we don't mind you using LLMs to hunt down a bug, but we **do** require YOU to be the one
  to verify the bug actually exists and the fix works.
- **Smoothing out your messages (for non-native English speakers)**. One of AI's biggest strengths isn't
  just programming assistance, it's also translations. If English isn't your first language, that's 100%
  okay by us — just let us know beforehand!
- **Drafting and creating pull requests**. We're going to be very specific about this one. We do **NOT** mean
  "let the AI do everything for you and vibe it out until it works". If you're going to use AI heavily in your
  workflow, you still need to be able to define a problem, and then break that problem down into smaller pieces.
  Additionally, we also don't mean you can stuff a bunch of bloat into a single PR. No human being on this
  planet wants to wake up and see a one billion diff on a pull request.  

## Where AI *ISN'T* allowed to be used

- **Any conversational area that requires back-and-forth communication**. This includes, but isn't limited to,
  GitHub issues, pull requests conversations, discussions, etc. It's very rude and unethical to use a chatbot
  to talk to other humans for you. This isn't a playground you can walk all over. Treat collaborators with
  dignity and respect. This is a **human** ran project, not an AI slop farm.
- **Blaming your broken or rejected code on the AI**. Think of it like this: skill is a base number, AI
  integration is squared of that number, and the product is the results you can produce. If you know what you're
  doing and actually care about putting in real engineering work, that product of the equation will be a very
  large number. On the other side of the coin, if you have no idea what you're doing, and you wouldn't be able
  to do the same thing by hand on your own, nothing but slop will ever come out.
- **Creating feature requests or bug reports**. As stated before, AI can help find bugs, but as also stated, 
  YOU have to be the one presenting that issue. Moreover, feature requests also follow the same rules for
  reasons we hope we don't need to mention.

## How to use it to contribute to the framework

When using AI to contribute, we highly recommend using **Claude Code**. The framework has a [plugin](https://github.com/flixelgdx/claude-configs)
that's used throughout the organization's repositories, including the base engine. Take a quick peek at the skills,
hooks and agents to get a good idea of the tools we use! The repositories `README` contains more thorough detail
on what it contains.

Most of our codebases also contain a `.claude/` configuration folder that loads the plugin and — for some specific
repos — contains special skills or agents that are tailored to that specific codebase.
