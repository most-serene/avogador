package eu.mostserene.avogador.exerciseservice.testcases;

import eu.mostserene.avogador.exerciseservice.exercises.codingexercises.CodingExercise;
import eu.mostserene.avogador.exerciseservice.storage.StorageService;
import eu.mostserene.avogador.exerciseservice.submissionresults.SubmissionResultService;
import eu.mostserene.avogador.exerciseservice.utils.NotFoundException;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Transactional
@Service
public class TestcaseServiceImpl implements TestcaseService {
    @Autowired
    private TestcaseRepository repository;
    @Autowired
    private SubmissionResultService submissionResultService;
    @Autowired
    private StorageService storageService;

    @Override
    public Optional<Testcase> getSimpleTestcase(UUID testcaseId) {
        return repository.findById(testcaseId);
    }

    @Override
    public Optional<TestcaseDetailDto> getTestcase(CodingExercise exercise, UUID testcaseId) {
        Optional<Testcase> testcase = repository.findById(testcaseId)
                .filter(tc -> tc.getExercise() != null && exercise.getId().equals(tc.getExercise().getId()));

        return testcase.map(tc -> {
            Optional<TestcaseIODto> testcaseIO = storageService.getTestcase(exercise, testcaseId);
            return testcaseIO.map(testcaseIODto -> tc.toDetailDto(testcaseIODto.getInput(), testcaseIODto.getOutput()))
                    .orElse(null);
        });
    }

    @Override
    public List<TestcaseDetailDto> getTestcasesFromExercise(CodingExercise exercise) throws IllegalStateException {
        List<Testcase> testcases = repository.findByExercise_Id(exercise.getId());
        List<TestcaseDetailDto> testcaseDetails = testcases.stream()
                .map(tc -> {
                    Optional<TestcaseIODto> testcaseIO = storageService.getTestcase(exercise, tc.getId());
                    return testcaseIO.map(testcaseIODto -> tc.toDetailDto(testcaseIODto.getInput(), testcaseIODto.getOutput()))
                            .orElse(null);
                })
                .filter(Objects::nonNull)
                .toList();

        if (testcases.size() != testcaseDetails.size()) {
            throw new IllegalStateException("Some testcase files are missing");
        }
        return testcaseDetails;
    }

    @Override
    public List<Testcase> getSimpleTestcasesFromExercise(CodingExercise exercise) {
        return repository.findByExercise_Id(exercise.getId());
    }

    @Override
    public TestcaseDetailDto createTestcase(TestcaseDetailDto testcase, CodingExercise exercise) {
        var savedTestcase = repository.save(new Testcase(exercise, testcase.getIsVisible(), testcase.getIndex()));

        storageService.createTestcase(exercise,
                savedTestcase.toDetailDto(testcase.getInput(), testcase.getOutput()));

        return testcase;
    }

    @Override
    public Testcase updateTestcaseIndex(Testcase testcase, int index) {
        testcase.setIndex(index);
        return repository.save(testcase);
    }

    @Override
    public TestcaseDetailDto updateTestcase(Testcase testcase, TestcaseDetailDto testcaseDto) {
        testcase.setName(testcaseDto.getName());
        testcase.setPoints(testcaseDto.getPoints());
        testcase.setIndex(testcaseDto.getIndex());
        testcase.setIsVisible(testcaseDto.getIsVisible());

        repository.save(testcase);
        storageService.updateTestcase(testcase.getExercise(), testcaseDto);
        return testcaseDto;
    }

    @Override
    @Transactional
    public void deleteTestcase(CodingExercise exercise, UUID testcaseId) {
        Testcase testcase = repository.findById(testcaseId)
                .filter(tc -> tc.getExercise() != null && exercise.getId().equals(tc.getExercise().getId()))
                .orElseThrow(() -> new NotFoundException("Testcase with id " + testcaseId + " not found"));
        submissionResultService.deleteSubmissionResultsByTestcaseId(testcase.getId());
        repository.deleteById(testcase.getId());
        storageService.deleteTestcase(exercise, testcaseId);
    }

    @Override
    public void deleteTestcases(CodingExercise exercise) {
        repository.findByExercise_Id(exercise.getId())
                .forEach(testcase -> {
                    submissionResultService.deleteSubmissionResultsByTestcaseId(testcase.getId());
                    repository.deleteById(testcase.getId());
                    storageService.deleteTestcase(exercise, testcase.getId());
                });
    }
}
