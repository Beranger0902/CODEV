package com.novacore.moderation.application;

import java.util.UUID;

/** Modérateur (ou administrateur) qui agit ; {@code admin} ouvre les sanctions les plus lourdes. */
public record Moderator(UUID id, boolean admin) {
}
