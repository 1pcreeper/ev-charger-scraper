class FetchDataException(Exception):
    """Base class for exceptions in this module."""
    pass


class BrowserProcessingException(Exception):
    """Exception raised for errors that occur during browser processing."""
    pass


class MappingDataException(Exception):
    pass


class ProcessingDataException(Exception):
    pass


class BadRequestException(Exception):
    pass
