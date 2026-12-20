package ee.schimke.composeai.cli.serve

import ee.schimke.composeai.uibuilder.protocol.DesignDocumentV1

/**
 * The document `ui_builder_copy_design_into` saves: [target] with [source]'s content.
 *
 * What a design *shows* comes from the source — its roots and nodes, the local components and token
 * bindings those nodes read, its asset registry and its canvas size. Asset bindings are copied as
 * they are: an embedded picture travels in the binding, and an uploaded one names a
 * content-addressed `storageKey` in the host's shared asset store, so the same bytes serve both
 * designs without a second upload.
 *
 * What the target *is* stays the target's — its id, revision, title, home, catalog pin, creation
 * time, host logic and the rest of its environment (theme, locale, density, …), so a person's
 * design keeps its identity and only its content moves.
 *
 * State variables are merged: the source's variables are added, because its nodes read them. With
 * [keepTargetStateVariables] (the default) a variable both designs declare keeps the target's
 * declaration and seeded value; without it the source's wins.
 */
internal fun copiedDesignDocument(
  source: DesignDocumentV1,
  target: DesignDocumentV1,
  keepTargetStateVariables: Boolean = true,
): DesignDocumentV1 =
  target.copy(
    roots = source.roots,
    nodes = source.nodes,
    components = source.components,
    tokenBindings = source.tokenBindings,
    assets = source.assets,
    environment =
      target.environment.copy(
        widthDp = source.environment.widthDp,
        heightDp = source.environment.heightDp,
      ),
    stateVariables =
      if (keepTargetStateVariables) source.stateVariables + target.stateVariables
      else target.stateVariables + source.stateVariables,
  )
