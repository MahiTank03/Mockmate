package com.mockmate.ai;

/** The only way the rest of the app talks to a language model. */
public interface LlmProvider {

    /** purpose and promptVersion are for the usage log only. They never hold user text. */
    record Request(String system, String prompt, double temperature, int maxTokens,
                   String purpose, String promptVersion) {
        public Request(String system, String prompt, double temperature, int maxTokens) {
            this(system, prompt, temperature, maxTokens, "unknown", "unknown");
        }
    }

    /** Token counts are null when the provider does not report them. */
    record Response(String text, Integer inTokens, Integer outTokens) {}

    String name();

    String model();

    /** Throws LlmException when the model cannot be reached or answers with an error. */
    Response generate(Request request);
}