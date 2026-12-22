package com.novacore.feed.domain;

/** Type déduit du contenu (jamais choisi par le client) : sert au filtre par type du fil. */
public enum PostType {

	TEXT,

	LINK,

	IMAGE,

	/** Présentation d'un projet CODEV. */
	PROJECT,

	/** Partage interne d'une autre publication, avec un commentaire facultatif. */
	SHARE

}
