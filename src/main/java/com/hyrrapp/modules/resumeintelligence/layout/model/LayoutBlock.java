package com.hyrrapp.modules.resumeintelligence.layout.model;

import com.hyrrapp.modules.resumeintelligence.layout.enums.BlockType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a single structural text block within a linearized resume layout.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LayoutBlock {

    private int pageNumber;
    private BlockType blockType;
    private String text;
    private int orderIndex;
    private String columnRole; // e.g. "LEFT_RAIL", "RIGHT_RAIL", "MAIN", "HEADER", "FOOTER", "GENERAL"
    private int lineCount;
}

