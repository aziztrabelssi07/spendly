package com.spendly.spendlyapi.entity;

/** Why a ticket analysis failed. The app words its message and its advice from it (E-07). */
public enum FailureReason {
    /** Nothing could be read on the image(s): the user should retake the photo. */
    UNREADABLE,
    /** The AI service could not be reached or is overloaded: a retry later will probably work. */
    AI_UNAVAILABLE,
    /** Anything else. */
    ERROR
}
