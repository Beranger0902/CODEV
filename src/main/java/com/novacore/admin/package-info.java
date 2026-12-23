/**
 * Administration (catalogue §18) : tableau de bord d'indicateurs et d'alertes, consultation du journal
 * d'audit, annonces de la plateforme.
 * <p>
 * Chaque module fournit ses propres indicateurs via {@link com.novacore.admin.DashboardContributor} ;
 * ce module ne lit directement aucune de leurs tables.
 */
@ApplicationModule(displayName = "Administration")
package com.novacore.admin;

import org.springframework.modulith.ApplicationModule;
