package com.hyrrapp.search.booleanquery;

import com.hyrrapp.search.booleanquery.ast.*;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Validates parsed Boolean AST structures against complexity guardrails, field allowlists,
 * and security boundaries (Module 61).
 */
@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class BooleanQueryValidator {

    private final BooleanQueryProperties properties;
    private final BooleanSearchFieldRegistry fieldRegistry;

    public BooleanQueryValidator() {
        this(new BooleanQueryProperties(), new BooleanSearchFieldRegistry());
    }

    /**
     * Validates the parsed AST expression against depth, complexity, field allowlists, and domain authorization.
     */
    public void validate(
            BooleanExpressionNode ast,
            SearchEntityType targetEntityType,
            SearchPrincipal principal
    ) {
        if (ast == null) {
            throw new BooleanQueryValidationException("Boolean expression must not be null");
        }

        // 1. Nesting depth check
        int depth = ast.depth();
        if (depth > properties.getMaxNestingDepth()) {
            throw new BooleanQueryValidationException("Boolean query nesting depth of " + depth
                    + " exceeds maximum permitted depth of " + properties.getMaxNestingDepth());
        }

        // 2. Expression node counts & complexity checks
        AtomicInteger orCount = new AtomicInteger(0);
        AtomicInteger notCount = new AtomicInteger(0);
        AtomicInteger fieldCount = new AtomicInteger(0);
        AtomicBoolean hasPositiveLeaf = new AtomicBoolean(false);

        traverseAndCount(ast, orCount, notCount, fieldCount, hasPositiveLeaf, targetEntityType, principal);

        if (orCount.get() > properties.getMaxOrClauses()) {
            throw new BooleanQueryValidationException("Number of OR clauses (" + orCount.get()
                    + ") exceeds maximum permitted limit of " + properties.getMaxOrClauses());
        }

        if (notCount.get() > properties.getMaxNotClauses()) {
            throw new BooleanQueryValidationException("Number of NOT negation clauses (" + notCount.get()
                    + ") exceeds maximum permitted limit of " + properties.getMaxNotClauses());
        }

        if (fieldCount.get() > properties.getMaxFieldPredicates()) {
            throw new BooleanQueryValidationException("Number of field-specific predicates (" + fieldCount.get()
                    + ") exceeds maximum permitted limit of " + properties.getMaxFieldPredicates());
        }

        // 3. Prohibit pure negation without any positive anchor
        if (!hasPositiveLeaf.get()) {
            throw new BooleanQueryValidationException("Pure negative search expressions without at least one positive matching clause are not permitted");
        }
    }

    private void traverseAndCount(
            BooleanExpressionNode node,
            AtomicInteger orCount,
            AtomicInteger notCount,
            AtomicInteger fieldCount,
            AtomicBoolean hasPositiveLeaf,
            SearchEntityType entityType,
            SearchPrincipal principal
    ) {
        if (node instanceof TermNode term) {
            hasPositiveLeaf.set(true);
            if (term.getFieldQualifier() != null) {
                fieldCount.incrementAndGet();
                fieldRegistry.validateFieldAccess(entityType, term.getFieldQualifier(), principal);
            }
        } else if (node instanceof PhraseNode phrase) {
            hasPositiveLeaf.set(true);
            if (phrase.getFieldQualifier() != null) {
                fieldCount.incrementAndGet();
                fieldRegistry.validateFieldAccess(entityType, phrase.getFieldQualifier(), principal);
            }
        } else if (node instanceof AndNode and) {
            traverseAndCount(and.getLeft(), orCount, notCount, fieldCount, hasPositiveLeaf, entityType, principal);
            traverseAndCount(and.getRight(), orCount, notCount, fieldCount, hasPositiveLeaf, entityType, principal);
        } else if (node instanceof OrNode or) {
            orCount.incrementAndGet();
            traverseAndCount(or.getLeft(), orCount, notCount, fieldCount, hasPositiveLeaf, entityType, principal);
            traverseAndCount(or.getRight(), orCount, notCount, fieldCount, hasPositiveLeaf, entityType, principal);
        } else if (node instanceof NotNode not) {
            notCount.incrementAndGet();
            // Inner of a NOT node does not count towards hasPositiveLeaf
            AtomicBoolean innerPositive = new AtomicBoolean(false);
            traverseAndCount(not.getExpression(), orCount, notCount, fieldCount, innerPositive, entityType, principal);
        } else if (node instanceof GroupNode group) {
            traverseAndCount(group.getInner(), orCount, notCount, fieldCount, hasPositiveLeaf, entityType, principal);
        }
    }
}

