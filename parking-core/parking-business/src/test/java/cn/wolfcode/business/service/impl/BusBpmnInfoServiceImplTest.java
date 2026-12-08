package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.BusBpmnInfo;
import cn.wolfcode.business.mapper.BusBpmnInfoMapper;
import org.activiti.engine.HistoryService;
import org.activiti.engine.RepositoryService;
import org.activiti.engine.RuntimeService;
import org.activiti.engine.repository.ProcessDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BusBpmnInfoServiceImplTest {
    @Mock private BusBpmnInfoMapper mapper;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS) private RepositoryService repository;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS) private RuntimeService runtime;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS) private HistoryService history;
    @InjectMocks private BusBpmnInfoServiceImpl service;

    private BusBpmnInfo info;

    @BeforeEach
    void setUp() {
        info = new BusBpmnInfo();
        info.setId(10L);
        info.setBpmnType(3);
        info.setProcessDefinitionKey("inspection");
    }

    @Test
    void activeInstancesPreventDeletion() {
        when(mapper.selectBusBpmnInfoById(10L)).thenReturn(info);
        when(runtime.createProcessInstanceQuery().processDefinitionKey("inspection").count()).thenReturn(1L);
        assertThrows(IllegalStateException.class, () -> service.deleteBusInfoById(10L));
        verify(repository, never()).deleteDeployment(anyString(), anyBoolean());
        verify(mapper, never()).deleteBpmnInfoById(anyLong());
    }

    @Test
    void completedHistoryPreventsDeletion() {
        when(mapper.selectBusBpmnInfoById(10L)).thenReturn(info);
        when(history.createHistoricProcessInstanceQuery().processDefinitionKey("inspection").count()).thenReturn(1L);
        assertThrows(IllegalStateException.class, () -> service.deleteBusInfoById(10L));
        verify(repository, never()).deleteDeployment(anyString(), anyBoolean());
        verify(mapper, never()).deleteBpmnInfoById(anyLong());
    }

    @Test
    void unusedDeploymentUsesNonCascadingDelete() {
        when(mapper.selectBusBpmnInfoById(10L)).thenReturn(info);
        ProcessDefinition definition = mock(ProcessDefinition.class);
        when(repository.createProcessDefinitionQuery().processDefinitionKey("inspection")
                .latestVersion().singleResult()).thenReturn(definition);
        when(definition.getDeploymentId()).thenReturn("deployment-1");
        when(mapper.deleteBpmnInfoById(10L)).thenReturn(1);
        assertEquals(1, service.deleteBusInfoById(10L));
        verify(repository).deleteDeployment("deployment-1", false);
    }

    @Test
    void engineRejectionDoesNotRemoveBusinessMetadata() {
        when(mapper.selectBusBpmnInfoById(10L)).thenReturn(info);
        ProcessDefinition definition = mock(ProcessDefinition.class);
        when(repository.createProcessDefinitionQuery().processDefinitionKey("inspection")
                .latestVersion().singleResult()).thenReturn(definition);
        when(definition.getDeploymentId()).thenReturn("deployment-1");
        doThrow(new IllegalStateException("concurrent instance"))
                .when(repository).deleteDeployment("deployment-1", false);
        assertThrows(IllegalStateException.class, () -> service.deleteBusInfoById(10L));
        verify(mapper, never()).deleteBpmnInfoById(anyLong());
    }

    @Test
    void legacyFlowCannotBeRemovedOrRead() {
        info.setBpmnType(0);
        when(mapper.selectBusBpmnInfoById(10L)).thenReturn(info);
        assertThrows(IllegalArgumentException.class, () -> service.deleteBusInfoById(10L));
        assertThrows(RuntimeException.class, () -> service.readResource(10L, "xml"));
        verifyNoInteractions(repository, runtime, history);
    }

    @Test
    void legacyFlowCannotBeDeployed() {
        MockMultipartFile file = new MockMultipartFile("file", "legacy.bpmn", "text/xml", new byte[]{1});
        assertThrows(IllegalArgumentException.class, () -> service.deploy(file, "legacy", 0, ""));
        verifyNoInteractions(repository, mapper);
    }

    @Test
    void listIgnoresLegacyTypeFilters() {
        BusBpmnInfo query = new BusBpmnInfo();
        query.setBpmnType(0);
        service.selectBusBpmnInfo(query);
        assertEquals(Integer.valueOf(3), query.getBpmnType());
        verify(mapper).selectBusBpmnInfoList(query);
    }
}
