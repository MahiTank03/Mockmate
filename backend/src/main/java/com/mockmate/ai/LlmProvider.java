package com.mockmate.ai;

/** The only way the rest of the app talks to a language model. */
public interface LlmProvider {

    record Request(String system, String prompt, double temperature, int maxTokens) {}

    /** Token counts are null when the provider does not report them. */
    record Response(String text, Integer inTokens, Integer outTokens) {}

    String name();

    String model();

    /** Throws LlmException when the model cannot be reached or answers with an error. */
    Response generate(Request request);
}