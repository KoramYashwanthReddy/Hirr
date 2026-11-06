package com.hyrrapp.modules.resumeintelligence.layout.dto;

import com.hyrrapp.modules.resumeintelligence.layout.enums.BlockType;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutBlock;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LayoutBlockDto {

    private int pageNumber;
    private BlockType blockType;
    private String blockTypeDescription;
    private String text;
    private int orderIndex;
    private String columnRole;
    private int lineCount;

    public static LayoutBlockDto fromModel(LayoutBlock block) {
        if (block == null) return null;
        return LayoutBlockDto.builder()
                .pageNumber(block.getPageNumber())
                .blockType(block.getBlockType())
                .blockTypeDescription(block.getBlockType() != null ? block.getBlockType().getDescription() : null)
                .text(block.getText())
                .orderIndex(block.getOrderIndex())
                .columnRole(block.getColumnRole())
                .lineCount(block.getLineCount())
                .build();
    }
}

