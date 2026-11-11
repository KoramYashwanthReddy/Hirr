package com.hyrrapp.modules.fraudring.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.*;

@Getter
@RequiredArgsConstructor
public class RelationshipGraph {

    private final Long companyId;
    private final Map<String, GraphNode> nodes = new LinkedHashMap<>();
    private final List<GraphEdge> edges = new ArrayList<>();
    private final Set<String> edgeKeys = new HashSet<>();
    private final Map<String, List<GraphEdge>> adjacencyList = new HashMap<>();
    private final Map<String, List<GraphEdge>> reverseAdjacencyList = new HashMap<>();

    public synchronized void addNode(GraphNode node) {
        if (node != null && node.getId() != null) {
            nodes.putIfAbsent(node.getId(), node);
        }
    }

    public synchronized boolean addEdge(GraphEdge edge) {
        if (edge == null || edge.getSourceId() == null || edge.getTargetId() == null) {
            return false;
        }
        String key = edge.getEdgeKey();
        if (edgeKeys.contains(key)) {
            return false;
        }
        edgeKeys.add(key);
        edges.add(edge);
        adjacencyList.computeIfAbsent(edge.getSourceId(), k -> new ArrayList<>()).add(edge);
        reverseAdjacencyList.computeIfAbsent(edge.getTargetId(), k -> new ArrayList<>()).add(edge);
        return true;
    }

    public GraphNode getNode(String id) {
        return nodes.get(id);
    }

    public List<GraphEdge> getOutEdges(String nodeId) {
        return adjacencyList.getOrDefault(nodeId, Collections.emptyList());
    }

    public List<GraphEdge> getInEdges(String nodeId) {
        return reverseAdjacencyList.getOrDefault(nodeId, Collections.emptyList());
    }

    public Set<String> getNeighbors(String nodeId) {
        Set<String> neighbors = new LinkedHashSet<>();
        for (GraphEdge out : getOutEdges(nodeId)) {
            neighbors.add(out.getTargetId());
        }
        for (GraphEdge in : getInEdges(nodeId)) {
            neighbors.add(in.getSourceId());
        }
        return neighbors;
    }

    public int getNodeCount() {
        return nodes.size();
    }

    public int getEdgeCount() {
        return edges.size();
    }

    /**
     * Identifies weakly connected components in the relationship graph.
     */
    public List<Set<String>> findConnectedComponents() {
        List<Set<String>> components = new ArrayList<>();
        Set<String> visited = new HashSet<>();

        for (String nodeId : nodes.keySet()) {
            if (!visited.contains(nodeId)) {
                Set<String> component = new LinkedHashSet<>();
                Queue<String> queue = new ArrayDeque<>();
                queue.add(nodeId);
                visited.add(nodeId);

                while (!queue.isEmpty()) {
                    String curr = queue.poll();
                    component.add(curr);

                    for (String neighbor : getNeighbors(curr)) {
                        if (!visited.contains(neighbor)) {
                            visited.add(neighbor);
                            queue.add(neighbor);
                        }
                    }
                }

                if (component.size() >= 2) {
                    components.add(component);
                }
            }
        }

        // Sort descending by component size
        components.sort((a, b) -> Integer.compare(b.size(), a.size()));
        return components;
    }
}

